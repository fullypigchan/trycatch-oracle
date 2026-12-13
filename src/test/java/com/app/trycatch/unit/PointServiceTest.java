package com.app.trycatch.unit;

import com.app.trycatch.dto.point.PointChargeRequestDTO;
import com.app.trycatch.dto.point.PointDetailsDTO;
import com.app.trycatch.dto.point.PointOperationResultDTO;
import com.app.trycatch.repository.point.PointDetailsDAO;
import com.app.trycatch.service.point.BootpayVerifier;
import com.app.trycatch.service.point.PointService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * PointService unit tests — no DB, no Spring context.
 *
 * Key invariants under test:
 *  - Server derives pointAmount from paymentAmount (1 star = 110 KRW incl. VAT)
 *  - orderId and receiptId must be present, non-blank, ≤120 chars
 *  - paymentAmount must be positive and divisible by 110
 *  - derived pointAmount must be in [10, 10_000]
 *  - client-sent pointAmount must equal server-computed value (prevents over-crediting)
 *  - duplicate orderId or receiptId rejected before any DB write
 *  - when Bootpay is enabled and verification fails, charge is refused
 *  - concurrent duplicate key (UK violation) → safe failure, no exception propagation
 */
@Tag("unit")
@ExtendWith(MockitoExtension.class)
class PointServiceTest {

    // 110 KRW / star (matches PointService.PRICE_PER_POINT)
    private static final int PRICE = 110;
    private static final int MIN_POINTS = 10;    // 1_100 KRW
    private static final int MAX_POINTS = 10_000; // 1_100_000 KRW

    @Mock
    private PointDetailsDAO pointDetailsDAO;

    @Mock
    private BootpayVerifier bootpayVerifier;

    private PointService pointService;

    @BeforeEach
    void setUp() {
        pointService = new PointService(pointDetailsDAO, bootpayVerifier);
    }

    // ── null / missing payment info ─────────────────────────────────────────────

    @Test
    @DisplayName("null request → failure without touching DB")
    void chargePoint_nullRequest_returnsFailure() {
        PointOperationResultDTO result = pointService.chargePoint(1L, null);

        assertThat(result.isSuccess()).isFalse();
        verifyNoInteractions(pointDetailsDAO);
    }

    @Test
    @DisplayName("blank orderId → failure without touching DB")
    void chargePoint_blankOrderId_returnsFailure() {
        PointOperationResultDTO result = pointService.chargePoint(1L, buildRequest("   ", "rcpt-01", MIN_POINTS * PRICE, MIN_POINTS));

        assertThat(result.isSuccess()).isFalse();
        verifyNoInteractions(pointDetailsDAO);
    }

    @Test
    @DisplayName("blank receiptId → failure without touching DB")
    void chargePoint_blankReceiptId_returnsFailure() {
        PointOperationResultDTO result = pointService.chargePoint(1L, buildRequest("order-01", "  ", MIN_POINTS * PRICE, MIN_POINTS));

        assertThat(result.isSuccess()).isFalse();
        verifyNoInteractions(pointDetailsDAO);
    }

    @Test
    @DisplayName("orderId longer than 120 chars → failure")
    void chargePoint_tooLongOrderId_returnsFailure() {
        String longId = "x".repeat(121);
        PointOperationResultDTO result = pointService.chargePoint(1L, buildRequest(longId, "rcpt-01", MIN_POINTS * PRICE, MIN_POINTS));

        assertThat(result.isSuccess()).isFalse();
        verifyNoInteractions(pointDetailsDAO);
    }

    // ── amount validation ───────────────────────────────────────────────────────

    @Test
    @DisplayName("paymentAmount ≤ 0 → failure")
    void chargePoint_nonPositiveAmount_returnsFailure() {
        PointOperationResultDTO result = pointService.chargePoint(1L, buildRequest("order-01", "rcpt-01", 0, 0));

        assertThat(result.isSuccess()).isFalse();
        verifyNoInteractions(pointDetailsDAO);
    }

    @Test
    @DisplayName("paymentAmount not divisible by 110 → failure")
    void chargePoint_amountNotDivisibleByPrice_returnsFailure() {
        // 1109 / 110 = 10.08... → not an integer, fails the % check
        PointOperationResultDTO result = pointService.chargePoint(1L, buildRequest("order-01", "rcpt-01", 1109, 10));

        assertThat(result.isSuccess()).isFalse();
    }

    @ParameterizedTest(name = "paymentAmount={0} computed pointAmount={1} < MIN(10) → failure")
    @CsvSource({"110, 1", "550, 5", "990, 9"})
    @DisplayName("computed pointAmount below minimum → failure")
    void chargePoint_computedPointsBelowMin_returnsFailure(int paymentAmount, int pointAmount) {
        PointOperationResultDTO result = pointService.chargePoint(1L, buildRequest("order-01", "rcpt-01", paymentAmount, pointAmount));

        assertThat(result.isSuccess()).isFalse();
    }

    @Test
    @DisplayName("computed pointAmount above maximum (10 001) → failure")
    void chargePoint_computedPointsAboveMax_returnsFailure() {
        int tooManyPoints = MAX_POINTS + 1;      // 10 001
        int amount = tooManyPoints * PRICE;      // 1 100 110
        PointOperationResultDTO result = pointService.chargePoint(1L, buildRequest("order-01", "rcpt-01", amount, tooManyPoints));

        assertThat(result.isSuccess()).isFalse();
    }

    @Test
    @DisplayName("client-sent pointAmount higher than server-computed → failure (over-crediting attack)")
    void chargePoint_clientAmountHigherThanComputed_returnsFailure() {
        int legitimatePayment = MIN_POINTS * PRICE; // 1 100 KRW → 10 stars
        int inflatedClaim = MIN_POINTS + 1;         // client claims 11 stars
        PointOperationResultDTO result = pointService.chargePoint(1L, buildRequest("order-01", "rcpt-01", legitimatePayment, inflatedClaim));

        assertThat(result.isSuccess()).isFalse();
    }

    // ── duplicate detection ──────────────────────────────────────────────────────

    @Test
    @DisplayName("existing orderId → rejected as already processed")
    void chargePoint_duplicateOrderId_returnsFailure() {
        // duplicate check happens before Bootpay — no need to stub isEnabled()
        when(pointDetailsDAO.findEarnCountByPaymentOrderId("dup-order")).thenReturn(1);

        PointOperationResultDTO result = pointService.chargePoint(1L,
                buildRequest("dup-order", "rcpt-01", MIN_POINTS * PRICE, MIN_POINTS));

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getMessage()).contains("이미 처리된");
    }

    @Test
    @DisplayName("existing receiptId → rejected as already processed")
    void chargePoint_duplicateReceiptId_returnsFailure() {
        when(pointDetailsDAO.findEarnCountByPaymentOrderId("order-01")).thenReturn(0);
        when(pointDetailsDAO.findEarnCountByPaymentReceiptId("dup-rcpt")).thenReturn(1);

        PointOperationResultDTO result = pointService.chargePoint(1L,
                buildRequest("order-01", "dup-rcpt", MIN_POINTS * PRICE, MIN_POINTS));

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getMessage()).contains("이미 처리된");
    }

    // ── Bootpay verification ─────────────────────────────────────────────────────

    @Test
    @DisplayName("Bootpay disabled → skips external call, charge succeeds")
    void chargePoint_bootpayDisabled_chargesSuccessfully() {
        when(bootpayVerifier.isEnabled()).thenReturn(false);
        stubCleanDuplicateChecks();
        when(pointDetailsDAO.setIndividualMemberPointDelta(eq(1L), eq(MIN_POINTS))).thenReturn(1);
        when(pointDetailsDAO.findCurrentPointByIndividualMemberId(1L)).thenReturn(MIN_POINTS);

        PointOperationResultDTO result = pointService.chargePoint(1L,
                buildRequest("order-01", "rcpt-01", MIN_POINTS * PRICE, MIN_POINTS));

        assertThat(result.isSuccess()).isTrue();
        verify(bootpayVerifier, never()).verify(any(), any(), anyInt());
        verify(pointDetailsDAO).save(any());
    }

    @Test
    @DisplayName("Bootpay enabled, verification fails → charge refused without DB write")
    void chargePoint_bootpayEnabled_verificationFails_returnsFailure() {
        when(bootpayVerifier.isEnabled()).thenReturn(true);
        stubCleanDuplicateChecks();
        when(bootpayVerifier.verify("rcpt-01", "order-01", MIN_POINTS * PRICE)).thenReturn(false);

        PointOperationResultDTO result = pointService.chargePoint(1L,
                buildRequest("order-01", "rcpt-01", MIN_POINTS * PRICE, MIN_POINTS));

        assertThat(result.isSuccess()).isFalse();
        verify(pointDetailsDAO, never()).save(any());
    }

    @Test
    @DisplayName("Bootpay enabled, verification succeeds → charge committed")
    void chargePoint_bootpayEnabled_verificationSucceeds_chargesSuccessfully() {
        when(bootpayVerifier.isEnabled()).thenReturn(true);
        stubCleanDuplicateChecks();
        when(bootpayVerifier.verify("rcpt-01", "order-01", MIN_POINTS * PRICE)).thenReturn(true);
        when(pointDetailsDAO.setIndividualMemberPointDelta(eq(1L), eq(MIN_POINTS))).thenReturn(1);
        when(pointDetailsDAO.findCurrentPointByIndividualMemberId(1L)).thenReturn(MIN_POINTS);

        PointOperationResultDTO result = pointService.chargePoint(1L,
                buildRequest("order-01", "rcpt-01", MIN_POINTS * PRICE, MIN_POINTS));

        assertThat(result.isSuccess()).isTrue();
        verify(pointDetailsDAO).save(any());
    }

    // ── concurrent duplicate protection ─────────────────────────────────────────

    @Test
    @DisplayName("DuplicateKeyException from save → safe failure (UK race condition)")
    void chargePoint_concurrentDuplicate_duplicateKeyException_returnsFailure() {
        when(bootpayVerifier.isEnabled()).thenReturn(false);
        stubCleanDuplicateChecks();
        doThrow(new DuplicateKeyException("uk_point_details_receipt")).when(pointDetailsDAO).save(any());

        PointOperationResultDTO result = pointService.chargePoint(1L,
                buildRequest("order-01", "rcpt-01", MIN_POINTS * PRICE, MIN_POINTS));

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getMessage()).contains("이미 처리된");
        // The exception must NOT propagate — it is handled inside the service
    }

    // ── usePoint ────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("usePoint with insufficient balance → IllegalStateException")
    void usePoint_insufficientBalance_throwsException() {
        // findEarnDetailsWithRemaining is not reached when balance check fails early
        when(pointDetailsDAO.findCurrentPointByIndividualMemberId(1L)).thenReturn(5);

        assertThatThrownBy(() -> pointService.usePoint(1L, 10))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("부족");
    }

    // ── helpers ──────────────────────────────────────────────────────────────────

    private PointChargeRequestDTO buildRequest(String orderId, String receiptId, int paymentAmount, int pointAmount) {
        PointChargeRequestDTO dto = new PointChargeRequestDTO();
        dto.setPaymentOrderId(orderId);
        dto.setPaymentReceiptId(receiptId);
        dto.setPaymentAmount(paymentAmount);
        dto.setPointAmount(pointAmount);
        return dto;
    }

    private void stubCleanDuplicateChecks() {
        when(pointDetailsDAO.findEarnCountByPaymentOrderId(anyString())).thenReturn(0);
        when(pointDetailsDAO.findEarnCountByPaymentReceiptId(anyString())).thenReturn(0);
    }
}
