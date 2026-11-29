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


FOLDER_BODY = ('M3,7.5 A2.5,2.5 0 0 1 5.5,5 H9.2 A1.5,1.5 0 0 1 10.3,5.5 L11.8,7 H18.5 '
               'A2.5,2.5 0 0 1 21,9.5 V17.5 A2.5,2.5 0 0 1 18.5,20 H5.5 A2.5,2.5 0 0 1 3,17.5 Z')
FOLDER_FACE = FOLDER_BODY + ' ' + circle(9, 12.6, 1.1) + ' ' + circle(15, 12.6, 1.1) + ' ' + smile(9.7, 14.3, 15.1, 2.4)

ICONS = {
    'ic_cat_ad': ('광고', [
        ('M3.5,10.2 A1.7,1.7 0 0 1 5.2,8.5 H7.5 L14.2,4.8 A1,1 0 0 1 15.7,5.7 V18.3 A1,1 0 0 1 14.2,19.2 '
         'L7.5,15.5 H5.2 A1.7,1.7 0 0 1 3.5,13.8 Z ' + circle(11.6, 10.8, 1), True),
        ('M17.2,8.8 Q19.6,12 17.2,15.2 L18.1,15.9 Q21.1,12 18.1,8.1 Z', False),
        ('M7.6,15.8 H9.4 L10.4,19.6 A0.9,0.9 0 0 1 9.5,20.6 H8.8 A0.9,0.9 0 0 1 7.9,19.9 Z', False),
    ]),
    'ic_cat_finance': ('금융', [  # 돼지 저금통
        (ellipse(12, 13, 8, 6) + ' ' + circle(15.6, 11.6, 0.95) + ' ' + rrect(9.6, 8.3, 4, 1.3, 0.65), True),
        ('M14.6,7.7 L17.3,4.6 Q17.8,4.2 18,4.8 L18.3,8.8 Z', False),
        (circle(20.2, 13.4, 1.7), False),
        (rrect(6.6, 17.2, 2.4, 3.4, 1.1), False),
        (rrect(14.4, 17.2, 2.4, 3.4, 1.1), False),
    ]),
    'ic_cat_realestate': ('부동산', [  # 하트 창문 집
        ('M12,3.2 Q12.6,3.2 13.1,3.6 L20.6,10 Q21.6,10.9 20.4,11.6 H19 V18.5 A2,2 0 0 1 17,20.5 H7 '
         'A2,2 0 0 1 5,18.5 V11.6 H3.6 Q2.4,10.9 3.4,10 L10.9,3.6 Q11.4,3.2 12,3.2 Z '
         'M12,17.6 C9.2,15.6 8.4,14.4 8.4,13.1 C8.4,11.9 9.3,11.1 10.3,11.1 C11.1,11.1 11.6,11.5 12,12.1 '
         'C12.4,11.5 12.9,11.1 13.7,11.1 C14.7,11.1 15.6,11.9 15.6,13.1 C15.6,14.4 14.8,15.6 12,17.6 Z', True),
    ]),
    'ic_cat_shopping': ('결제·쇼핑', [  # 웃는 쇼핑백
        ('M8.5,8 V7 A3.5,3.5 0 0 1 15.5,7 V8 H13.8 V7 A1.8,1.8 0 0 0 10.2,7 V8 Z', False),
        ('M5.8,8 H18.2 A1,1 0 0 1 19.2,9 L18.6,18.6 A2,2 0 0 1 16.6,20.5 H7.4 A2,2 0 0 1 5.4,18.6 L4.8,9 '
         'A1,1 0 0 1 5.8,8 Z ' + circle(9.7, 12.5, 1) + ' ' + circle(14.3, 12.5, 1) + ' ' + smile(9.8, 14.2, 15.2, 2.4), True),
    ]),
    'ic_cat_delivery': ('배달·생활', [  # 웃는 그릇
        ('M3,11 H21 A9,9 0 0 1 3,11 Z ' + circle(9.5, 13.9, 0.95) + ' ' + circle(14.5, 13.9, 0.95) + ' '
         + smile(10.3, 13.7, 16.2, 2), True),
        (rrect(7.9, 4.6, 1.6, 4.4, 0.8), False),
        (rrect(11.2, 3.2, 1.6, 5.8, 0.8), False),
        (rrect(14.5, 4.6, 1.6, 4.4, 0.8), False),
    ]),
    'ic_cat_transport': ('교통·이동', [  # 동글 자동차
        ('M4,12.5 Q4.3,10.8 6,10.4 L7.3,7.2 Q7.8,6 9.2,6 H14.8 Q16.2,6 16.7,7.2 L18,10.4 Q19.7,10.8 20,12.5 '
         'V16 A1.5,1.5 0 0 1 18.5,17.5 H5.5 A1.5,1.5 0 0 1 4,16 Z '
         'M8.9,7.6 H15.1 Q15.5,7.6 15.7,8 L16.6,10.3 H7.4 L8.3,8 Q8.5,7.6 8.9,7.6 Z '
         + circle(6.9, 13.6, 1.1) + ' ' + circle(17.1, 13.6, 1.1) + ' ' + smile(10.4, 13.6, 14.2, 1.6), True),
        (circle(7.6, 18.2, 2), False),
        (circle(16.4, 18.2, 2), False),
    ]),
    'ic_cat_jobs': ('구인·부업', [  # 동글 서류가방
        ('M8.8,7.5 V6.2 A2,2 0 0 1 10.8,4.2 H13.2 A2,2 0 0 1 15.2,6.2 V7.5 H13.6 V6.3 A0.6,0.6 0 0 0 13,5.7 '
         'H11 A0.6,0.6 0 0 0 10.4,6.3 V7.5 Z', False),
        (rrect(3, 7.5, 18, 12.5, 3.2) + ' ' + circle(8.8, 12.4, 1) + ' ' + circle(15.2, 12.4, 1) + ' '
         + smile(10, 14, 15, 2.2), True),
    ]),
    'ic_cat_messenger': ('메신저·메일', [  # 말풍선
        (ellipse(12, 11.2, 9, 7.4) + ' ' + circle(8, 11.2, 1.25) + ' ' + circle(12, 11.2, 1.25) + ' '
         + circle(16, 11.2, 1.25), True),
        ('M6.4,16.2 L5,20.8 L10.4,17.7 Z', False),
    ]),
    'ic_cat_social': ('소셜', [  # 반짝이는 하트
        ('M12,20.5 C5.5,16 3,12.8 3,9.6 C3,6.9 5.1,5 7.5,5 C9.4,5 10.9,6 12,7.6 C13.1,6 14.6,5 16.5,5 '
         'C18.9,5 21,6.9 21,9.6 C21,12.8 18.5,16 12,20.5 Z ' + ellipse(7.4, 9.2, 1.1, 1.6), True),
    ]),
    'ic_cat_content': ('콘텐츠·게임', [  # 게임기
        ('M7,7.5 H17 A5,5 0 0 1 21.6,14.4 L20.6,17.6 A2.4,2.4 0 0 1 16.6,18.4 L14.8,16.3 H9.2 L7.4,18.4 '
         'A2.4,2.4 0 0 1 3.4,17.6 L2.4,14.4 A5,5 0 0 1 7,7.5 Z '
         'M6.3,10.4 H7.7 V11.8 H9.1 V13.2 H7.7 V14.6 H6.3 V13.2 H4.9 V11.8 H6.3 Z '
         + circle(16, 11.4, 1.05) + ' ' + circle(18.1, 13.5, 1.05), True),
    ]),
    'ic_cat_news': ('뉴스·포털', [  # 신문
        (rrect(3.5, 4, 17, 16, 2.6) + ' ' + rrect(6, 6.8, 12, 2.4, 1.2) + ' ' + rrect(6, 11, 5, 6.2, 1.2) + ' '
         + rrect(12.8, 11.2, 5.2, 1.4, 0.7) + ' ' + rrect(12.8, 13.6, 5.2, 1.4, 0.7) + ' '
         + rrect(12.8, 16, 5.2, 1.4, 0.7), True),
    ]),
    'ic_cat_public': ('공공·통신', [  # 동글 관공서
        ('M12,2.8 L21,8 Q21.4,8.9 20.4,9 H3.6 Q2.6,8.9 3,8 Z', False),
        (rrect(4.5, 10, 15, 10.5, 2) + ' ' + rrect(6.8, 12, 2.4, 3, 1.2) + ' ' + rrect(14.8, 12, 2.4, 3, 1.2)
         + ' M10.3,20.5 V16.6 A1.7,1.7 0 0 1 13.7,16.6 V20.5 Z', True),
    ]),
    'ic_cat_phone': ('폰·사진·건강', [  # 카메라
        ('M4.5,7.5 H7.6 L9,5.3 Q9.3,4.8 9.9,4.8 H14.1 Q14.7,4.8 15,5.3 L16.4,7.5 H19.5 A2,2 0 0 1 21.5,9.5 '
         'V17.5 A2,2 0 0 1 19.5,19.5 H4.5 A2,2 0 0 1 2.5,17.5 V9.5 A2,2 0 0 1 4.5,7.5 Z '
         + circle(12, 13.3, 4) + ' ' + circle(12, 13.3, 2.3) + ' ' + circle(18.3, 10.2, 0.9), True),
    ]),
    'ic_cat_other': ('기타', [(FOLDER_FACE, True)]),
    'ic_folder': ('알림 폴더', [(FOLDER_FACE, True)]),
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
    # 런처 아이콘: 웃는 폴더 + 노란 알림 점 (108dp 캔버스 가운데)
    launcher = [(FOLDER_FACE, True), ((circle(19.6, 6.2, 2.6), '#FFFFC93C'), False)]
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
        for (_, (f, p)), bg in zip(ICONS.items(), ['#9E9E9E', '#E53935', '#E53935', '#1E88E5', '#1E88E5', '#1E88E5', '#1E88E5',
                                                    '#E53935', '#1E88E5', '#43A047', '#43A047', '#E53935', '#43A047', '#43A047', '#3D5AFE']))
    (ROOT / 'tools/icons_preview.html').write_text(
        '<html><meta charset="utf-8"><body style="margin:0;background:#1b1f2e;font-family:Noto Sans CJK KR;color:#fff">'
        '<style>.g{display:flex;flex-wrap:wrap;gap:22px;padding:24px;width:900px}.c{text-align:center;font-size:18px}'
        '.t{width:130px;height:130px;border-radius:36px;display:flex;align-items:center;justify-content:center;margin-bottom:8px}</style>'
        f'<div class="g">{cells}</div></body></html>', encoding='utf-8')
    print(len(ICONS), 'icons written')
