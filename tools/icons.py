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


FOLDER = ('M2.5,7 A2,2 0 0 1 4.5,5 H9.3 A1.6,1.6 0 0 1 10.4,5.45 L11.9,6.9 H19.5 A2,2 0 0 1 21.5,8.9 '
          'V17.5 A2,2 0 0 1 19.5,19.5 H4.5 A2,2 0 0 1 2.5,17.5 Z')

# iOS 느낌: 단순한 꽉 찬 도형, 둥근 모서리, 얼굴·장식 없음 (SF Symbols를 베끼지 않은 자체 도형)
ICONS = {
    'ic_cat_ad': ('광고', [
        ('M3,10.3 A1.8,1.8 0 0 1 4.8,8.5 H7.6 L15,4.6 A0.9,0.9 0 0 1 16.3,5.4 V18.6 A0.9,0.9 0 0 1 15,19.4 '
         'L7.6,15.5 H4.8 A1.8,1.8 0 0 1 3,13.7 Z', False),
        ('M18.2,9.4 A0.9,0.9 0 0 1 19.6,8.9 A4.2,4.2 0 0 1 19.6,15.1 A0.9,0.9 0 0 1 18.2,14.6 Z', False),
        ('M7.8,16.2 H10.2 L11,19.6 A0.9,0.9 0 0 1 10.1,20.7 H9.3 A0.9,0.9 0 0 1 8.4,20 Z', False),
    ]),
    'ic_cat_finance': ('금융', [  # 카드
        (rrect(2.5, 5, 19, 14, 2.6) + ' M2.5,8.4 H21.5 V10.8 H2.5 Z ' + rrect(5, 14, 5, 2, 1), True),
    ]),
    'ic_cat_realestate': ('부동산', [  # 집
        ('M11.1,3.4 A1.4,1.4 0 0 1 12.9,3.4 L20.6,10 A0.9,0.9 0 0 1 20,11.6 H18.8 V18.6 A1.9,1.9 0 0 1 16.9,20.5 '
         'H14.2 V15.4 A1.2,1.2 0 0 0 13,14.2 H11 A1.2,1.2 0 0 0 9.8,15.4 V20.5 H7.1 A1.9,1.9 0 0 1 5.2,18.6 '
         'V11.6 H4 A0.9,0.9 0 0 1 3.4,10 Z', False),
    ]),
    'ic_cat_shopping': ('결제·쇼핑', [  # 가방
        ('M8.3,8 V7.2 A3.7,3.7 0 0 1 15.7,7.2 V8 H14 V7.2 A2,2 0 0 0 10,7.2 V8 Z', False),
        ('M5.6,8 H18.4 A1.1,1.1 0 0 1 19.5,9.1 L18.9,18.6 A2,2 0 0 1 16.9,20.5 H7.1 A2,2 0 0 1 5.1,18.6 '
         'L4.5,9.1 A1.1,1.1 0 0 1 5.6,8 Z', False),
    ]),
    'ic_cat_delivery': ('배달·생활', [  # 포크와 나이프
        (rrect(5, 3, 1.3, 5.8, 0.65), False),
        (rrect(7.35, 3, 1.3, 5.8, 0.65), False),
        (rrect(9.7, 3, 1.3, 5.8, 0.65), False),
        ('M5,8.2 H11 V9.4 A3,3 0 0 1 8.85,12.3 V19.9 A0.85,0.85 0 0 1 7.15,19.9 V12.3 A3,3 0 0 1 5,9.4 Z', False),
        ('M15,3.4 A0.6,0.6 0 0 1 15.7,2.9 C17.9,3.5 19,6.4 19,10 V12.6 H16.8 V19.9 A0.9,0.9 0 0 1 15,19.9 Z', False),
    ]),
    'ic_cat_transport': ('교통·이동', [  # 자동차
        ('M4.2,11.2 L6,6.6 A2,2 0 0 1 7.9,5.3 H16.1 A2,2 0 0 1 18,6.6 L19.8,11.2 A2,2 0 0 1 21,13 V17.2 '
         'A1,1 0 0 1 20,18.2 H19 V19.4 A1.1,1.1 0 0 1 16.8,19.4 V18.2 H7.2 V19.4 A1.1,1.1 0 0 1 5,19.4 V18.2 '
         'H4 A1,1 0 0 1 3,17.2 V13 A2,2 0 0 1 4.2,11.2 Z '
         'M7.6,7.3 H16.4 L17.7,10.8 H6.3 Z ' + circle(6.6, 14.3, 1.25) + ' ' + circle(17.4, 14.3, 1.25), True),
    ]),
    'ic_cat_jobs': ('구인·부업', [  # 서류가방
        ('M9,7.5 V5.8 A1.6,1.6 0 0 1 10.6,4.2 H13.4 A1.6,1.6 0 0 1 15,5.8 V7.5 H13.4 V6 A0.4,0.4 0 0 0 13,5.6 '
         'H11 A0.4,0.4 0 0 0 10.6,6 V7.5 Z', False),
        (rrect(2.5, 7.5, 19, 12.5, 2.4) + ' M2.5,12.2 H21.5 V13.4 H2.5 Z', True),
    ]),
    'ic_cat_messenger': ('메신저·메일', [  # 말풍선
        (ellipse(12, 11, 9.3, 7.6), False),
        ('M5.2,15.6 Q5.4,18.8 3.6,20.4 Q7.2,20.4 9.6,18 Z', False),
    ]),
    'ic_cat_social': ('소셜', [  # 사람 둘
        (circle(9, 7.8, 3.3), False),
        ('M2.2,18.6 C2.2,15 5.1,13 9,13 C12.9,13 15.8,15 15.8,18.6 A1,1 0 0 1 14.8,19.6 H3.2 A1,1 0 0 1 2.2,18.6 Z', False),
        (circle(16.6, 8.6, 2.6), False),
        ('M16.4,13.1 C19.6,13.1 21.8,14.8 21.8,17.9 A0.9,0.9 0 0 1 20.9,18.8 H17.3 C17.3,16.4 16.6,14.6 15.2,13.3 '
         'C15.6,13.2 16,13.1 16.4,13.1 Z', False),
    ]),
    'ic_cat_content': ('콘텐츠·게임', [  # 재생 화면
        (rrect(2.5, 5, 19, 14, 3) + ' M10,9.2 A0.6,0.6 0 0 1 10.9,8.7 L15.2,11.5 A0.6,0.6 0 0 1 15.2,12.5 '
         'L10.9,15.3 A0.6,0.6 0 0 1 10,14.8 Z', True),
    ]),
    'ic_cat_news': ('뉴스·포털', [  # 신문
        (rrect(3.5, 3.8, 17, 16.4, 2.4) + ' ' + rrect(6.2, 6.6, 11.6, 2.2, 0.6) + ' ' + rrect(6.2, 10.8, 5, 5.8, 0.8)
         + ' ' + rrect(12.8, 10.8, 5, 1.4, 0.6) + ' ' + rrect(12.8, 13.3, 5, 1.4, 0.6) + ' '
         + rrect(6.2, 17.2, 11.6, 1.2, 0.6), True),
    ]),
    'ic_cat_public': ('공공·통신', [  # 기둥 건물
        ('M11.4,2.9 A1.2,1.2 0 0 1 12.6,2.9 L20.9,7.4 A0.8,0.8 0 0 1 20.5,8.9 H3.5 A0.8,0.8 0 0 1 3.1,7.4 Z', False),
        (rrect(4.5, 10, 2.3, 7, 0.6), False),
        (rrect(8.6, 10, 2.3, 7, 0.6), False),
        (rrect(13.1, 10, 2.3, 7, 0.6), False),
        (rrect(17.2, 10, 2.3, 7, 0.6), False),
        (rrect(2.8, 18, 18.4, 2.5, 0.8), False),
    ]),
    'ic_cat_phone': ('폰·사진·건강', [  # 사진
        (rrect(2.5, 4.5, 19, 15, 2.6) + ' M5,17 L9.4,11.4 A0.7,0.7 0 0 1 10.5,11.4 L13.4,15 L15.1,12.9 '
         'A0.7,0.7 0 0 1 16.2,12.9 L19,17 Z ' + circle(15.6, 8.6, 1.7), True),
    ]),
    'ic_cat_other': ('기타', [(FOLDER, False)]),
    'ic_folder': ('알림 폴더', [(FOLDER, False)]),
}

ROOT = pathlib.Path(__file__).resolve().parent.parent
DRAW = ROOT / 'app/src/main/res/drawable'


def vector(paths, size=24, group=''):
    body = ''
    for d, eo in paths:
        fill = '\n        android:fillType="evenOdd"' if eo else ''
        color = '#FFFFFFFF'
        if isinstance(d, tuple):  # (path, color)
            d, color = d
        body += f'''
    <path
        android:fillColor="{color}"{fill}
        android:pathData="{d}" />'''
    if group:
        body = f'\n    <group {group}>' + body.replace('\n', '\n    ') + '\n    </group>'
    return f'''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="{size}dp"
    android:height="{size}dp"
    android:viewportWidth="{size}"
    android:viewportHeight="{size}">{body}
</vector>
'''


if __name__ == '__main__':
    for name, (_, paths) in ICONS.items():
        (DRAW / f'{name}.xml').write_text(vector(paths), encoding='utf-8')
    # 런처 아이콘: 흰 폴더 + 빨간 알림 배지 (108dp 캔버스 가운데)
    launcher = [(FOLDER, False), ((circle(19.4, 6.4, 2.9), '#FFFF3B30'), False)]
    (DRAW / 'ic_launcher_fg.xml').write_text(vector(launcher, 108,
        'android:scaleX="2.25"\n        android:scaleY="2.25"\n        android:translateX="27"\n        android:translateY="27"'),
        encoding='utf-8')

    def svg(paths):
        out = ''
        for d, eo in paths:
            col = '#fff'
            if isinstance(d, tuple):
                d, col = d
            out += f'<path fill="{col}" fill-rule="{"evenodd" if eo else "nonzero"}" d="{d}"/>'
        return out
    cells = ''.join(
        f'<div class="c"><div class="t" style="background:{bg}"><svg viewBox="0 0 24 24" width="96" height="96">{svg(p)}</svg></div><div>{f}</div></div>'
        for (_, (f, p)), bg in zip(ICONS.items(), ['#8E8E93', '#FF3B30', '#FF3B30', '#007AFF', '#007AFF', '#007AFF', '#007AFF',
                                                    '#FF3B30', '#007AFF', '#34C759', '#34C759', '#FF3B30', '#34C759', '#34C759', '#007AFF']))
    (ROOT / 'tools/icons_preview.html').write_text(
        '<html><meta charset="utf-8"><body style="margin:0;background:#F2F2F7;font-family:Noto Sans CJK KR;color:#111">'
        '<style>.g{display:flex;flex-wrap:wrap;gap:22px;padding:24px;width:900px}.c{text-align:center;font-size:18px}'
        '.t{width:130px;height:130px;border-radius:30px;display:flex;align-items:center;justify-content:center;margin-bottom:8px}</style>'
        f'<div class="g">{cells}</div></body></html>', encoding='utf-8')
    print(len(ICONS), 'icons written')
