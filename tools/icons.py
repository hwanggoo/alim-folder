"""귀여운 카테고리 아이콘 → Android vector drawable + 미리보기 HTML 생성.
실행: python3 tools/icons.py  (저장소 루트에서)

아이콘 하나 = 여러 path. 각 path는 (pathData, evenOdd) — evenOdd면 안쪽 도형이 구멍(눈·입·창문)이 된다.
알림 아이콘은 단색 실루엣만 보이므로 귀여움은 둥근 모양 + 구멍으로 낸 얼굴로 표현."""
import pathlib


def circle(cx, cy, r):
    return f'M{cx - r},{cy} A{r},{r} 0 1 0 {cx + r},{cy} A{r},{r} 0 1 0 {cx - r},{cy} Z'


def ellipse(cx, cy, rx, ry):
    return f'M{cx - rx},{cy} A{rx},{ry} 0 1 0 {cx + rx},{cy} A{rx},{ry} 0 1 0 {cx - rx},{cy} Z'


def rrect(x, y, w, h, r):
    return (f'M{x + r},{y} H{x + w - r} A{r},{r} 0 0 1 {x + w},{y + r} V{y + h - r} '
            f'A{r},{r} 0 0 1 {x + w - r},{y + h} H{x + r} A{r},{r} 0 0 1 {x},{y + h - r} '
            f'V{y + r} A{r},{r} 0 0 1 {x + r},{y} Z')


def smile(x0, x1, y, depth):
    mid = (x0 + x1) / 2
    return f'M{x0},{y} Q{mid},{y + depth} {x1},{y} Q{mid},{y + depth * 0.55} {x0},{y} Z'


FOLDER = ('M3,7 A1.8,1.8 0 0 1 4.8,5.2 H9.4 L11.4,7.2 H19.2 A1.8,1.8 0 0 1 21,9 V17.2 '
          'A1.8,1.8 0 0 1 19.2,19 H4.8 A1.8,1.8 0 0 1 3,17.2 Z')

# 선으로만 그린 심볼 (둥근 끝, 선 굵기 1.8). 각 항목 = 선 path 목록
ICONS = {
    'ic_cat_ad': ('광고', [
        'M4,10 V14 A1,1 0 0 0 5,15 H7.5 L15,19 V5 L7.5,9 H5 A1,1 0 0 0 4,10 Z',
        'M18,9.3 A3.6,3.6 0 0 1 18,14.7',
        'M8.2,15.4 L9.3,19.5',
    ]),
    'ic_cat_finance': ('금융', [rrect(3, 5.5, 18, 13, 2.5), 'M3,9.8 H21', 'M6.5,15 H10']),
    'ic_cat_realestate': ('부동산', ['M3.8,10.6 L12,4 L20.2,10.6', 'M6,9 V19.5 H18 V9', 'M10,19.5 V14.5 H14 V19.5']),
    'ic_cat_shopping': ('결제·쇼핑', [
        'M5.5,8 H18.5 L17.7,19.4 A1.1,1.1 0 0 1 16.6,20.4 H7.4 A1.1,1.1 0 0 1 6.3,19.4 Z',
        'M9,10.5 V7 A3,3 0 0 1 15,7 V10.5',
    ]),
    'ic_cat_delivery': ('배달·생활', [
        'M6,3.5 V8.3 A2.2,2.2 0 0 0 10.4,8.3 V3.5', 'M8.2,3.5 V20.5',
        'M16.6,20.5 V3.5 C18.4,4.6 19.2,7 19.2,9.6 V13.2 H16.6',
    ]),
    'ic_cat_transport': ('자동차·교통', [
        'M4,17 V12.6 L6,7.4 A1.6,1.6 0 0 1 7.5,6.4 H16.5 A1.6,1.6 0 0 1 18,7.4 L20,12.6 V17 Z',
        'M4,12.6 H20', 'M6.6,17 V19.2', 'M17.4,17 V19.2', 'M7.2,14.8 H8.4', 'M15.6,14.8 H16.8',
    ]),
    'ic_cat_jobs': ('구인·부업', [
        rrect(3, 7.5, 18, 12, 2.2),
        'M9,7.5 V5.6 A1.1,1.1 0 0 1 10.1,4.5 H13.9 A1.1,1.1 0 0 1 15,5.6 V7.5', 'M3,12.6 H21',
    ]),
    'ic_cat_messenger': ('메신저·메일', [
        'M12,4 C17,4 20.5,7.1 20.5,11 C20.5,14.9 17,18 12,18 C11,18 10,17.9 9.1,17.6 L5,19.5 L6.1,16 '
        'C4.5,14.7 3.5,13 3.5,11 C3.5,7.1 7,4 12,4 Z',
    ]),
    'ic_cat_social': ('소셜', [
        circle(9, 8.2, 3), 'M3.5,19.5 C3.5,15.8 6,13.9 9,13.9 C12,13.9 14.5,15.8 14.5,19.5',
        'M15,5.4 A2.9,2.9 0 0 1 15,11', 'M16.9,14 C19.2,14.5 20.6,16.3 20.6,19.5',
    ]),
    'ic_cat_content': ('콘텐츠·게임', [rrect(3, 5, 18, 14, 2.6), 'M10.2,9.2 L15,12 L10.2,14.8 Z']),
    'ic_cat_news': ('뉴스·포털', [rrect(4, 3.8, 16, 16.4, 2.2), 'M7.5,8.2 H16.5', 'M7.5,11.8 H16.5', 'M7.5,15.4 H13']),
    'ic_cat_public': ('공공·통신', [
        'M3.5,8.6 L12,4 L20.5,8.6 Z', 'M6,11.4 V17', 'M10,11.4 V17', 'M14,11.4 V17', 'M18,11.4 V17', 'M3.5,20 H20.5',
    ]),
    'ic_cat_phone': ('폰·사진·건강', [
        rrect(3, 5, 18, 14, 2.4), 'M3.6,16.8 L9,11.5 L13,15.5 L15.4,13.1 L20.4,17.6', circle(15.8, 9, 1.4),
    ]),
    'ic_cat_other': ('기타', [FOLDER]),
    'ic_folder': ('알림 폴더', [FOLDER]),
}

ROOT = pathlib.Path(__file__).resolve().parent.parent
DRAW = ROOT / 'app/src/main/res/drawable'


def vector(paths, size=24, group='', color='#FFFFFFFF', width=1.6, extra=''):
    body = ''
    for d in paths:
        body += f"""
    <path
        android:fillColor="#00000000"
        android:strokeColor="{color}"
        android:strokeWidth="{width}"
        android:strokeLineCap="round"
        android:strokeLineJoin="round"
        android:pathData="{d}" />"""
    body += extra
    if group:
        body = f'\n    <group {group}>' + body.replace('\n', '\n    ') + '\n    </group>'
    return f"""<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="{size}dp"
    android:height="{size}dp"
    android:viewportWidth="{size}"
    android:viewportHeight="{size}">{body}
</vector>
"""


# 중요도별 톤: (옅은 배경, 진한 선) — 같은 색 계열로 맞춤
TONES = {
    '높음': ('#FFF0E1', '#C8681C'),
    '보통': ('#E7F0FF', '#2F6FD6'),
    '낮음': ('#E4F5EA', '#2E9457'),
    '광고': ('#EEEEF1', '#707078'),
}
LEVEL = {'광고': '광고', '금융': '높음', '부동산': '높음', '결제·쇼핑': '보통', '배달·생활': '보통', '자동차·교통': '보통',
         '구인·부업': '보통', '메신저·메일': '높음', '소셜': '보통', '콘텐츠·게임': '낮음', '뉴스·포털': '낮음',
         '공공·통신': '높음', '폰·사진·건강': '낮음', '기타': '낮음', '알림 폴더': '보통'}

if __name__ == '__main__':
    for name, (_, paths) in ICONS.items():
        (DRAW / f'{name}.xml').write_text(vector(paths), encoding='utf-8')
    # 런처 아이콘: 옅은 파랑 배경 + 진한 파랑 선 폴더 + 주황 점
    dot = f"""
    <path
        android:fillColor="#FFE08A3C"
        android:pathData="{circle(19.2, 6.4, 2.4)}" />"""
    (DRAW / 'ic_launcher_fg.xml').write_text(vector([FOLDER], 108,
        'android:scaleX="2.25"\n        android:scaleY="2.25"\n        android:translateX="27"\n        android:translateY="27"',
        color='#FF2F6FD6', width=1.5, extra=dot), encoding='utf-8')

    def svg(paths, col, w=1.6):
        return ''.join(f'<path fill="none" stroke="{col}" stroke-width="{w}" stroke-linecap="round" '
                       f'stroke-linejoin="round" d="{d}"/>' for d in paths)
    cells = ''
    for _, (f, p) in ICONS.items():
        bg, ink = TONES[LEVEL[f]]
        cells += f'<div class="c"><div class="t" style="background:{bg}"><svg viewBox="0 0 24 24" width="64" height="64">{svg(p, ink)}</svg></div><div>{f}</div></div>'
    chips = ''
    for f, on in [('금융', True), ('부동산', False), ('결제·쇼핑', False), ('콘텐츠·게임', False), ('광고', False)]:
        bg, ink = TONES[LEVEL[f]]
        p = ICONS[[k for k, v in ICONS.items() if v[0] == f][0]][1]
        style = f'background:{ink};color:#fff' if on else f'background:{bg};color:{ink}'
        chips += (f'<span class="chip" style="{style}"><svg viewBox="0 0 24 24" width="22" height="22">'
                  f'{svg(p, "#fff" if on else ink, 1.8)}</svg>{f} {3 if on else 2}</span>')
    rows = ''
    for f, app, txt in [('금융', 'Investing.com', 'AI가 고른 12월 추천 종목 곧 공개'), ('결제·쇼핑', '네이버페이', '올영세일 최대 1만원 포인트 적립'),
                        ('광고', '잡코리아', '(광고) 오늘의 AI추천 공고')]:
        bg, ink = TONES[LEVEL[f]]
        p = ICONS[[k for k, v in ICONS.items() if v[0] == f][0]][1]
        rows += (f'<div class="row"><div class="ri" style="background:{bg}"><svg viewBox="0 0 24 24" width="30" height="30">{svg(p, ink)}</svg></div>'
                 f'<div><div class="rh" style="color:{ink}">{f} · {app}</div><div class="rb">{txt}</div></div></div>')
    (ROOT / 'tools/icons_preview.html').write_text(
        '<html><meta charset="utf-8"><body style="margin:0;background:#FAFAFB;font-family:Noto Sans CJK KR;color:#1C1C1E">'
        '<style>.g{display:flex;flex-wrap:wrap;gap:20px;padding:24px 24px 8px;width:900px}.c{text-align:center;font-size:16px;color:#3A3A3C}'
        '.t{width:112px;height:112px;border-radius:28px;display:flex;align-items:center;justify-content:center;margin-bottom:8px}'
        '.chips{padding:8px 24px;display:flex;gap:10px}.chip{display:inline-flex;align-items:center;gap:6px;padding:9px 16px;border-radius:20px;font-size:17px;font-weight:600}'
        '.row{display:flex;gap:14px;align-items:center;padding:12px 24px;width:600px}.ri{width:48px;height:48px;border-radius:14px;display:flex;align-items:center;justify-content:center}'
        '.rh{font-size:14px;font-weight:600}.rb{font-size:17px;margin-top:2px}</style>'
        f'<div class="g">{cells}</div><div class="chips">{chips}</div>{rows}</body></html>', encoding='utf-8')
    print(len(ICONS), 'icons written')
