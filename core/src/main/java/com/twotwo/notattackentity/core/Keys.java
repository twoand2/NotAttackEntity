package com.twotwo.notattackentity.core;

/** 번역 키. 모든 버전이 같은 lang 파일을 쓰도록 여기서만 정의한다. */
public final class Keys {
    public static final String MOD_ID = "notattackentity";

    public static final String KEY_TOGGLE = "key.notattackentity.toggle";
    public static final String KEY_CATEGORY = "key.categories.notattackentity";

    public static final String MSG_ENTITY = "notattackentity.msg.entity";
    public static final String MSG_TYPE = "notattackentity.msg.type";
    public static final String MSG_NONE = "notattackentity.msg.none";
    public static final String MSG_BLOCKED = "notattackentity.msg.blocked";
    /** 번역 파일이 있는 언어 (영어는 en_ 로 시작하면 전부 포함). core는 Java 8 문법만 쓴다(1.12.2 공유) */
    private static final java.util.Set<String> TRANSLATED = new java.util.HashSet<>(java.util.Arrays.asList(
            "ko_kr", "ja_jp", "zh_cn", "zh_tw", "es_es", "pt_br", "ru_ru", "de_de", "fr_fr"));

    private Keys() {}

    /**
     * 번역이 없는 언어는 게임이 en_us 문구로 대신 보여 준다.
     * 그 사람들은 영어가 익숙하지 않을 수 있어서, en_us에만 있는 쉬운 영어 문구(키 + ".simple")를 쓴다.
     */
    public static String forLanguage(String key, String languageCode) {
        String lang = languageCode == null ? "" : languageCode.toLowerCase(java.util.Locale.ROOT);
        if (lang.startsWith("en_") || TRANSLATED.contains(lang)) return key;
        return key + ".simple";
    }

    public static String messageFor(ProtectList.State state) {
        if (state == ProtectList.State.ENTITY) return MSG_ENTITY;
        if (state == ProtectList.State.TYPE) return MSG_TYPE;
        return MSG_NONE;
    }
}
