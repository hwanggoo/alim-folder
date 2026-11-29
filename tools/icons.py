"""카테고리 아이콘 정의 → Android vector drawable + 미리보기 HTML 생성.
실행: python3 tools/icons.py  (저장소 루트에서)"""
import pathlib

# 이름: (폴더, path, evenOdd 여부)  — 24x24 기준 흰색 실루엣
ICONS = {
    'ic_cat_ad': ('광고', 'M3,10 L3,14 L6,14 L13,18 L13,6 L6,10 Z M15,9 L15,15 C16.5,14.5 17.5,13.3 17.5,12 C17.5,10.7 16.5,9.5 15,9 Z M6,15 L7.5,20 L10,20 L8.5,15.5 Z', False),
    'ic_cat_finance': ('금융', 'M3,19 H21 V21 H3 Z M4,13 H7 V18 H4 Z M10.5,9 H13.5 V18 H10.5 Z M17,5 H20 V18 H17 Z', False),
    'ic_cat_realestate': ('부동산', 'M12,3 L2,12 H5 V20 H10 V15 H14 V20 H19 V12 H22 Z', False),
    'ic_cat_shopping': ('결제·쇼핑', 'M5,8 H19 L18,20 H6 Z M9,8 V6.5 A3,3 0 0 1 15,6.5 V8 H13.4 V6.5 A1.4,1.4 0 0 0 10.6,6.5 V8 Z', False),
    'ic_cat_delivery': ('배달·생활', 'M3,11 H21 A9,9 0 0 1 3,11 Z M8,4 V8.5 H9.6 V4 Z M11.2,3 V8.5 H12.8 V3 Z M14.4,4 V8.5 H16 V4 Z', False),
    'ic_cat_transport': ('교통·이동', 'M5,11 L7,6 H17 L19,11 H20 A1,1 0 0 1 21,12 V17 H19 V19 H16 V17 H8 V19 H5 V17 H3 V12 A1,1 0 0 1 4,11 Z M8.2,7.5 L7,10.5 H17 L15.8,7.5 Z M5,13 V15 H7.5 V13 Z M16.5,13 V15 H19 V13 Z', True),
    'ic_cat_jobs': ('구인·부업', 'M9,4 H15 A1,1 0 0 1 16,5 V7 H20 A1,1 0 0 1 21,8 V19 A1,1 0 0 1 20,20 H4 A1,1 0 0 1 3,19 V8 A1,1 0 0 1 4,7 H8 V5 A1,1 0 0 1 9,4 Z M10,7 H14 V5.6 H10 Z', True),
    'ic_cat_messenger': ('메신저·메일', 'M4,4 H20 A2,2 0 0 1 22,6 V15 A2,2 0 0 1 20,17 H11 L6,21 V17 H4 A2,2 0 0 1 2,15 V6 A2,2 0 0 1 4,4 Z', False),
    'ic_cat_social': ('소셜', 'M6,8 A3,3 0 1 0 12,8 A3,3 0 1 0 6,8 Z M2,19 C2,15.5 5,13.5 9,13.5 C13,13.5 16,15.5 16,19 Z M14,9 A2.5,2.5 0 1 0 19,9 A2.5,2.5 0 1 0 14,9 Z M17,13.6 C20,13.8 22,15.6 22,19 H17.5 C17.5,16.8 16.6,15 14.9,13.8 Z', False),
    'ic_cat_content': ('콘텐츠·게임', 'M2,12 A10,10 0 1 0 22,12 A10,10 0 1 0 2,12 Z M10,8 L16,12 L10,16 Z', True),
    'ic_cat_news': ('뉴스·포털', 'M4,4 H20 V20 H4 Z M6.5,7 H17.5 V10 H6.5 Z M6.5,12 H11.5 V17.5 H6.5 Z M13,12 H17.5 V13.5 H13 Z M13,15 H17.5 V16.5 H13 Z', True),
    'ic_cat_public': ('공공·통신', 'M12,2 L22,7 V9 H2 V7 Z M4,10 H6.5 V17 H4 Z M8.5,10 H11 V17 H8.5 Z M13,10 H15.5 V17 H13 Z M17.5,10 H20 V17 H17.5 Z M2,18 H22 V21 H2 Z', False),
    'ic_cat_phone': ('폰·사진·건강', 'M3,4 H21 V20 H3 Z M5,6 H19 V18 H5 Z M6,17 L10,11 L13,15 L15,13 L18,17 Z M14,8.5 A1.5,1.5 0 1 0 17,8.5 A1.5,1.5 0 1 0 14,8.5 Z', True),
    'ic_cat_other': ('기타', 'M3,6 A1,1 0 0 1 4,5 H10 L12,7 H20 A1,1 0 0 1 21,8 V18 A1,1 0 0 1 20,19 H4 A1,1 0 0 1 3,18 Z', False),
}

ROOT = pathlib.Path(__file__).resolve().parent.parent
DRAW = ROOT / 'app/src/main/res/drawable'

def vector(path, even_odd):
    fill = '\n        android:fillType="evenOdd"' if even_odd else ''
    return f'''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FFFFFFFF"{fill}
        android:pathData="{path}" />
</vector>
'''

if __name__ == '__main__':
    for name, (_, path, eo) in ICONS.items():
        (DRAW / f'{name}.xml').write_text(vector(path, eo), encoding='utf-8')
    cells = ''.join(
        f'<div class="c"><div class="t"><svg viewBox="0 0 24 24" width="96" height="96"><path fill="#fff" fill-rule="{"evenodd" if eo else "nonzero"}" d="{p}"/></svg></div><div>{f}</div></div>'
        for _, (f, p, eo) in ICONS.items())
    (ROOT / 'tools/icons_preview.html').write_text(
        '<html><meta charset="utf-8"><body style="margin:0;background:#1b1f2e;font-family:Noto Sans CJK KR;color:#fff">'
        '<style>.g{display:flex;flex-wrap:wrap;gap:22px;padding:24px;width:900px}.c{text-align:center;font-size:18px}'
        '.t{width:130px;height:130px;border-radius:28px;background:#3949AB;display:flex;align-items:center;justify-content:center;margin-bottom:8px}</style>'
        f'<div class="g">{cells}</div></body></html>', encoding='utf-8')
    print(len(ICONS), 'icons written')
