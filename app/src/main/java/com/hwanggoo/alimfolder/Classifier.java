package com.hwanggoo.alimfolder;

import java.util.List;
import java.util.regex.Pattern;

/** 알림 텍스트로 광고 / 보호(절대 숨기지 않음) 여부를 판단. */
final class Classifier {

    // 정보통신망법상 광고성 정보 표기: "(광고)" — 괄호/대괄호, 공백 변형까지 허용
    private static final Pattern AD = Pattern.compile("[\\(\\[（【]\\s*광\\s*고\\s*[\\)\\]）】]");

    // 이런 단어가 있으면 광고 표기가 있어도 절대 숨기지 않음
    private static final String[] PROTECTED = {
            "로그인", "보안", "인증번호", "인증 번호", "본인확인", "본인 확인",
            "심야거래", "심야시간", "비밀번호", "해외결제", "이상거래"
    };

    private Classifier() {}

    static boolean isProtected(String text) {
        for (String k : PROTECTED) {
            if (text.contains(k)) return true;
        }
        return false;
    }

    static boolean isAd(String text, List<String> extraKeywords) {
        if (AD.matcher(text).find()) return true;
        for (String k : extraKeywords) {
            if (!k.isEmpty() && text.contains(k)) return true;
        }
        return false;
    }
}
