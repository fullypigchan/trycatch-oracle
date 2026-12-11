// 마이페이지 '딱! 맞는 원픽 공고' AI 맞춤 추천
// 페이지는 기존 인기 공고로 먼저 그리고, AI 결과는 비동기로 받아 위에 덧붙인다(AI 지연·장애가 화면을 막지 않음).
(() => {
    const box = document.getElementById("aiOnepick");
    const list = document.getElementById("aiOnepickList");
    const summary = document.getElementById("aiOnepickSummary");
    if (!box || !list) return;

    const esc = (s) => String(s ?? "").replace(/[&<>"']/g, (c) =>
        ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);

    fetch("/api/ai/recommend", { headers: { Accept: "application/json" } })
        .then((res) => (res.status === 200 ? res.json() : null))
        .then((data) => {
            if (!data || !data.items || data.items.length === 0) return;
            summary.textContent = data.summary || "최근 활동을 바탕으로 골랐어요.";
            list.innerHTML = data.items.map((item) => `
                <li class="ai-onepick-item">
                    <a href="/experience/program/${Number(item.program_id)}" target="_blank">
                        <span class="ai-onepick-company">${esc(item.company)}</span>
                        <strong class="ai-onepick-title">${esc(item.title)}</strong>
                        <span class="ai-onepick-reason">${esc(item.reason)}</span>
                        <span class="ai-onepick-deadline">~${esc(item.deadline)}</span>
                    </a>
                </li>`).join("");
            box.hidden = false;
        })
        .catch(() => { /* AI 실패 시 기존 인기 공고만 표시 */ });
})();
