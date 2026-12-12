"""라이브 TRY-CATCH 사이트를 열되 CSS/JS 요청만 로컬 파일로 바꿔 끼워 모바일 레이아웃을 미리 본다.
서버 재배포 없이 CSS 수정 결과를 확인하는 용도. (템플릿 HTML 변경은 배포 후에만 반영됨)

사용:
  python3 scripts/mobile-preview.py /qna/list /mypage/mypage --user jiwoo --out /tmp/shots
  --device "iPhone 13" | "Galaxy S9+"(320px) | "desktop"(1280px, 데스크톱 회귀 확인)
출력: 페이지별 상태코드, 최종 URL, 문서 가로폭(scrollWidth)과 화면폭, 화면폭을 넘는 요소 상위 8개, 스크린샷 경로
"""
import argparse, os, pathlib
from playwright.sync_api import sync_playwright

B = "https://54-253-176-155.sslip.io"
STATIC = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/static"
TYPES = {".css": "text/css", ".js": "application/javascript"}

OVER = """(W)=>{const out=[];for(const e of document.querySelectorAll('body *')){const r=e.getBoundingClientRect();
if(r.width>0&&r.right>W+1&&getComputedStyle(e).position!=='fixed'){const p=e.parentElement?e.parentElement.getBoundingClientRect():null;
if(!p||p.right<=W+1)out.push([e.tagName.toLowerCase()+'.'+String(e.className||'').trim().split(/\\s+/).slice(0,2).join('.'),Math.round(r.left),Math.round(r.width)])}}
return [document.documentElement.scrollWidth,out.slice(0,8)]}"""


def local_file(url_path):
    for cand in (url_path, url_path.removeprefix("/static")):
        f = STATIC / cand.lstrip("/")
        if f.is_file():
            return f
    return None


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("paths", nargs="+")
    ap.add_argument("--user", choices=["jiwoo", "nextstep_hr"])
    ap.add_argument("--device", default="iPhone 13")
    ap.add_argument("--out", default="/tmp/tc-mobile")
    a = ap.parse_args()
    os.makedirs(a.out, exist_ok=True)
    with sync_playwright() as p:
        b = p.chromium.launch()
        opts = {"viewport": {"width": 1280, "height": 900}} if a.device == "desktop" else dict(p.devices[a.device])
        ctx = b.new_context(**opts)

        def route(r):
            path = r.request.url.split(B, 1)[-1].split("?")[0]
            f = local_file(path)
            if f and f.suffix in TYPES:
                r.fulfill(status=200, body=f.read_bytes(), headers={"content-type": TYPES[f.suffix]})
            else:
                r.continue_()

        ctx.route(B + "/**/*.css*", route)
        ctx.route(B + "/**/*.js*", route)
        pg = ctx.new_page()
        if a.user:
            pg.request.post(B + "/main/log-in", form={"memberId": a.user, "memberPassword": "1234"}, max_redirects=0)
        W = pg.viewport_size["width"]
        for path in a.paths:
            r = pg.goto(B + path, wait_until="networkidle")
            pg.wait_for_timeout(600)
            sw, over = pg.evaluate(OVER, W)
            shot = os.path.join(a.out, f"{a.device.replace(' ', '_')}_{(a.user or 'anon')}_{path.strip('/').replace('/', '_') or 'root'}.png")
            pg.screenshot(path=shot, full_page=True)
            print(f"{path} {r.status if r else '-'} -> {pg.url.replace(B, '')} | scrollWidth={sw} viewport={W} {'OK' if sw <= W else 'OVERFLOW'}")
            for o in over:
                print("    over:", o)
            print("    shot:", shot)
        b.close()


if __name__ == "__main__":
    main()
