package kr.honestinvestigator.game;

/** 받침에 따라 조사를 고른다. 예: josa("보안실", "으로", "로") → "보안실로" */
public final class Josa {

    private Josa() {
    }

    public static String josa(String word, String withBatchim, String withoutBatchim) {
        if (word == null || word.isEmpty()) {
            return word;
        }
        char last = word.charAt(word.length() - 1);
        if (last < 0xAC00 || last > 0xD7A3) {
            return word + withBatchim + "/" + withoutBatchim;
        }
        int jong = (last - 0xAC00) % 28;
        boolean batchim = jong != 0;
        // '로'는 ㄹ 받침 뒤에서도 '로'
        if ("으로".equals(withBatchim) && jong == 8) {
            batchim = false;
        }
        return word + (batchim ? withBatchim : withoutBatchim);
    }

    public static String eulReul(String word) {
        return josa(word, "을", "를");
    }

    public static String euro(String word) {
        return josa(word, "으로", "로");
    }

    public static String gwaWa(String word) {
        return josa(word, "과", "와");
    }

    public static String eunNeun(String word) {
        return josa(word, "은", "는");
    }

    public static String iGa(String word) {
        return josa(word, "이", "가");
    }
}
