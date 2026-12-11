const toggle = document.getElementById("chatbotToggle");
const container = document.getElementById("chatbotContainer");
const messages = document.getElementById("chatbotMessages");
const chatInput = document.getElementById("chatbotInput");
const sendBtn = document.getElementById("chatbotSend");

// 토글 기능
toggle.addEventListener("click", (e) => {
    toggle.classList.toggle("active");
    container.classList.toggle("active");
    if (container.classList.contains("active")) {
        chatInput.focus();
    }
});

// 대화 기록(최근 10개)을 서버에 함께 보내 후속 질문("그거 마감 언제야?")도 이해하게 한다
const chatHistory = [];
let sending = false;

const escapeHtml = (str) => String(str ?? "").replace(/[&<>"']/g, (c) =>
    ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);

// 메시지 전송 함수: Spring /api/ai/chat → AI 서버(RAG: TiDB 벡터 검색 + Claude)
async function sendMessage(text) {
    const question = text.trim();
    if (!question || sending) return;
    sending = true;
    sendBtn.disabled = true;

    addMessage(escapeHtml(question), "user");
    chatInput.value = "";
    showTyping();

    let reply = "지금은 상담봇이 응답할 수 없어요. 잠시 후 다시 시도해 주세요.";
    let sources = [];
    try {
        const res = await fetch("/api/ai/chat", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ question, history: chatHistory.slice(-10) }),
        });
        const data = await res.json().catch(() => null);
        if (data && data.answer) {
            reply = data.answer;
            sources = data.sources || [];
            if (res.ok) {
                chatHistory.push({ role: "user", content: question }, { role: "assistant", content: reply });
            }
        }
    } catch (e) {
        // 네트워크 오류 → 기본 안내 문구
    } finally {
        hideTyping();
        sending = false;
        sendBtn.disabled = false;
    }

    // AI 답변도 사용자 입력처럼 이스케이프 후 줄바꿈만 허용(XSS 방지)
    let html = escapeHtml(reply).replace(/\n/g, "<br>");
    if (sources.length > 0) {
        html += '<div class="chatbot-sources">' + sources.map((s) =>
            `<a href="/experience/program/${Number(s.program_id)}" target="_blank">📌 ${escapeHtml(s.title)} · ${escapeHtml(s.company)}</a>`
        ).join("") + "</div>";
    }
    addMessage(html, "bot");
}

// 메시지 추가 함수
function addMessage(text, type) {
    const time = new Date().toLocaleTimeString("ko-KR", {
        hour: "2-digit",
        minute: "2-digit",
    });

    const avatarSvg =
        type === "bot"
            ? '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 400 400"><defs><radialGradient id="bodyGradient" cx="50%" cy="40%" r="60%"><stop offset="0%" stop-color="#008f52"/><stop offset="100%" stop-color="#006e3f"/></radialGradient><radialGradient id="cheekGradient" cx="50%" cy="50%" r="50%"><stop offset="0%" stop-color="#ff9999"/><stop offset="100%" stop-color="#ffb3b3"/></radialGradient><radialGradient id="bellyGradient" cx="50%" cy="30%" r="70%"><stop offset="0%" stop-color="#00a85a"/><stop offset="100%" stop-color="#008f52"/></radialGradient></defs><circle cx="200" cy="200" r="180" fill="#e8f5e9" opacity="0.5"/><ellipse cx="200" cy="280" rx="90" ry="70" fill="url(#bodyGradient)"/><ellipse cx="200" cy="290" rx="55" ry="45" fill="url(#bellyGradient)"/><ellipse cx="200" cy="160" rx="100" ry="85" fill="url(#bodyGradient)"/><ellipse cx="115" cy="95" rx="25" ry="20" fill="#006e3f"/><ellipse cx="118" cy="95" rx="15" ry="12" fill="#ff9999" opacity="0.6"/><ellipse cx="285" cy="95" rx="25" ry="20" fill="#006e3f"/><ellipse cx="282" cy="95" rx="15" ry="12" fill="#ff9999" opacity="0.6"/><ellipse cx="200" cy="180" rx="70" ry="50" fill="#008f52" opacity="0.5"/><ellipse cx="200" cy="175" rx="35" ry="28" fill="#004d2b"/><ellipse cx="200" cy="172" rx="28" ry="20" fill="#003d22"/><ellipse cx="188" cy="170" rx="6" ry="5" fill="#002815"/><ellipse cx="212" cy="170" rx="6" ry="5" fill="#002815"/><ellipse cx="195" cy="165" rx="8" ry="5" fill="#005533" opacity="0.5"/><ellipse cx="155" cy="135" rx="22" ry="24" fill="#1a1a1a"/><ellipse cx="160" cy="130" rx="10" ry="12" fill="white"/><circle cx="158" cy="128" r="4" fill="white" opacity="0.8"/><ellipse cx="245" cy="135" rx="22" ry="24" fill="#1a1a1a"/><ellipse cx="250" cy="130" rx="10" ry="12" fill="white"/><circle cx="248" cy="128" r="4" fill="white" opacity="0.8"/><ellipse cx="120" cy="165" rx="20" ry="15" fill="url(#cheekGradient)" opacity="0.7"/><ellipse cx="280" cy="165" rx="20" ry="15" fill="url(#cheekGradient)" opacity="0.7"/><path d="M 180 195 Q 200 215 220 195" stroke="#003d22" stroke-width="4" fill="none" stroke-linecap="round"/><line x1="130" y1="175" x2="155" y2="180" stroke="#004d2b" stroke-width="2" stroke-linecap="round"/><line x1="128" y1="185" x2="155" y2="185" stroke="#004d2b" stroke-width="2" stroke-linecap="round"/><line x1="130" y1="195" x2="155" y2="190" stroke="#004d2b" stroke-width="2" stroke-linecap="round"/><line x1="270" y1="175" x2="245" y2="180" stroke="#004d2b" stroke-width="2" stroke-linecap="round"/><line x1="272" y1="185" x2="245" y2="185" stroke="#004d2b" stroke-width="2" stroke-linecap="round"/><line x1="270" y1="195" x2="245" y2="190" stroke="#004d2b" stroke-width="2" stroke-linecap="round"/><ellipse cx="130" cy="320" rx="30" ry="20" fill="#006e3f"/><ellipse cx="120" cy="325" rx="8" ry="6" fill="#004d2b"/><ellipse cx="135" cy="328" rx="8" ry="6" fill="#004d2b"/><ellipse cx="270" cy="320" rx="30" ry="20" fill="#006e3f"/><ellipse cx="265" cy="328" rx="8" ry="6" fill="#004d2b"/><ellipse cx="280" cy="325" rx="8" ry="6" fill="#004d2b"/><circle cx="290" cy="100" r="5" fill="#ffeb3b" opacity="0.8"/><circle cx="310" cy="120" r="3" fill="#ffeb3b" opacity="0.6"/><circle cx="100" cy="110" r="4" fill="#ffeb3b" opacity="0.7"/></svg>'
            : '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 12C14.21 12 16 10.21 16 8C16 5.79 14.21 4 12 4C9.79 4 8 5.79 8 8C8 10.21 9.79 12 12 12ZM12 14C9.33 14 4 15.34 4 18V20H20V18C20 15.34 14.67 14 12 14Z"/></svg>';

    const messageDiv = document.createElement("div");
    messageDiv.className = "chatbot-message " + type;
    messageDiv.innerHTML =
        '<div class="chatbot-message-avatar">' +
        avatarSvg +
        "</div>" +
        "<div>" +
        '<div class="chatbot-message-content">' +
        text +
        "</div>" +
        '<div class="chatbot-message-time">' +
        time +
        "</div>" +
        "</div>";

    messages.appendChild(messageDiv);
    messages.scrollTop = messages.scrollHeight;
}

// 타이핑 인디케이터
function showTyping() {
    const typingDiv = document.createElement("div");
    typingDiv.className = "chatbot-message bot";
    typingDiv.id = "typingIndicator";
    typingDiv.innerHTML =
        '<div class="chatbot-message-avatar">' +
        '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 400 400"><defs><radialGradient id="bodyGradient" cx="50%" cy="40%" r="60%"><stop offset="0%" stop-color="#008f52"/><stop offset="100%" stop-color="#006e3f"/></radialGradient><radialGradient id="cheekGradient" cx="50%" cy="50%" r="50%"><stop offset="0%" stop-color="#ff9999"/><stop offset="100%" stop-color="#ffb3b3"/></radialGradient><radialGradient id="bellyGradient" cx="50%" cy="30%" r="70%"><stop offset="0%" stop-color="#00a85a"/><stop offset="100%" stop-color="#008f52"/></radialGradient></defs><circle cx="200" cy="200" r="180" fill="#e8f5e9" opacity="0.5"/><ellipse cx="200" cy="280" rx="90" ry="70" fill="url(#bodyGradient)"/><ellipse cx="200" cy="290" rx="55" ry="45" fill="url(#bellyGradient)"/><ellipse cx="200" cy="160" rx="100" ry="85" fill="url(#bodyGradient)"/><ellipse cx="115" cy="95" rx="25" ry="20" fill="#006e3f"/><ellipse cx="118" cy="95" rx="15" ry="12" fill="#ff9999" opacity="0.6"/><ellipse cx="285" cy="95" rx="25" ry="20" fill="#006e3f"/><ellipse cx="282" cy="95" rx="15" ry="12" fill="#ff9999" opacity="0.6"/><ellipse cx="200" cy="180" rx="70" ry="50" fill="#008f52" opacity="0.5"/><ellipse cx="200" cy="175" rx="35" ry="28" fill="#004d2b"/><ellipse cx="200" cy="172" rx="28" ry="20" fill="#003d22"/><ellipse cx="188" cy="170" rx="6" ry="5" fill="#002815"/><ellipse cx="212" cy="170" rx="6" ry="5" fill="#002815"/><ellipse cx="195" cy="165" rx="8" ry="5" fill="#005533" opacity="0.5"/><ellipse cx="155" cy="135" rx="22" ry="24" fill="#1a1a1a"/><ellipse cx="160" cy="130" rx="10" ry="12" fill="white"/><circle cx="158" cy="128" r="4" fill="white" opacity="0.8"/><ellipse cx="245" cy="135" rx="22" ry="24" fill="#1a1a1a"/><ellipse cx="250" cy="130" rx="10" ry="12" fill="white"/><circle cx="248" cy="128" r="4" fill="white" opacity="0.8"/><ellipse cx="120" cy="165" rx="20" ry="15" fill="url(#cheekGradient)" opacity="0.7"/><ellipse cx="280" cy="165" rx="20" ry="15" fill="url(#cheekGradient)" opacity="0.7"/><path d="M 180 195 Q 200 215 220 195" stroke="#003d22" stroke-width="4" fill="none" stroke-linecap="round"/><line x1="130" y1="175" x2="155" y2="180" stroke="#004d2b" stroke-width="2" stroke-linecap="round"/><line x1="128" y1="185" x2="155" y2="185" stroke="#004d2b" stroke-width="2" stroke-linecap="round"/><line x1="130" y1="195" x2="155" y2="190" stroke="#004d2b" stroke-width="2" stroke-linecap="round"/><line x1="270" y1="175" x2="245" y2="180" stroke="#004d2b" stroke-width="2" stroke-linecap="round"/><line x1="272" y1="185" x2="245" y2="185" stroke="#004d2b" stroke-width="2" stroke-linecap="round"/><line x1="270" y1="195" x2="245" y2="190" stroke="#004d2b" stroke-width="2" stroke-linecap="round"/><ellipse cx="130" cy="320" rx="30" ry="20" fill="#006e3f"/><ellipse cx="120" cy="325" rx="8" ry="6" fill="#004d2b"/><ellipse cx="135" cy="328" rx="8" ry="6" fill="#004d2b"/><ellipse cx="270" cy="320" rx="30" ry="20" fill="#006e3f"/><ellipse cx="265" cy="328" rx="8" ry="6" fill="#004d2b"/><ellipse cx="280" cy="325" rx="8" ry="6" fill="#004d2b"/><circle cx="290" cy="100" r="5" fill="#ffeb3b" opacity="0.8"/><circle cx="310" cy="120" r="3" fill="#ffeb3b" opacity="0.6"/><circle cx="100" cy="110" r="4" fill="#ffeb3b" opacity="0.7"/></svg>' +
        "</div>" +
        '<div class="chatbot-message-content">' +
        '<div class="chatbot-typing"><span></span><span></span><span></span></div>' +
        "</div>";
    messages.appendChild(typingDiv);
    messages.scrollTop = messages.scrollHeight;
}

function hideTyping() {
    const typing = document.getElementById("typingIndicator");
    if (typing) typing.remove();
}

// 전송 버튼 클릭
sendBtn.addEventListener("click", (e) => {
    sendMessage(chatInput.value);
});

// Enter 키 전송
chatInput.addEventListener("keydown", (e) => {
    if (e.key === "Enter" && !e.isComposing) {
        sendMessage(chatInput.value);
    }
});

// Esc 키 챗봇 창 닫기
document.addEventListener("keydown", (e) => {
    if (e.key === "Escape") {
        toggle.classList.remove("active");
        container.classList.remove("active");
    }
});
