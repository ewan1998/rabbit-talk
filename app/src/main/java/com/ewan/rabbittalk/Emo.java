package com.ewan.rabbittalk;

import android.content.Context;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import androidx.core.content.ContextCompat;

/** 토끼 이모티콘 목록 (도트 12개 + 캐릭터 12개) */
public final class Emo {

    public static final String[] LABELS = {
            "집가고싶어요", "퇴근!", "안녕!", "고마워요", "넵!", "ㅋㅋㅋㅋ",
            "커피 콜?", "배고파요", "졸려요", "화나요", "귯!", "후덜덜스"
    };

    public static final int[] DOT = {
            R.drawable.dot_01, R.drawable.dot_02, R.drawable.dot_03, R.drawable.dot_04,
            R.drawable.dot_05, R.drawable.dot_06, R.drawable.dot_07, R.drawable.dot_08,
            R.drawable.dot_09, R.drawable.dot_10, R.drawable.dot_11, R.drawable.dot_12
    };

    public static final int[] CHAR = {
            R.drawable.char_01, R.drawable.char_02, R.drawable.char_03, R.drawable.char_04,
            R.drawable.char_05, R.drawable.char_06, R.drawable.char_07, R.drawable.char_08,
            R.drawable.char_09, R.drawable.char_10, R.drawable.char_11, R.drawable.char_12
    };

    private Emo() {}

    /** "dot_01" 같은 키 → 번호(0부터). 모르는 키면 -1 */
    private static int index(String key) {
        if (key == null || key.length() < 3) return -1;
        try {
            int n = Integer.parseInt(key.substring(key.length() - 2)) - 1;
            return (n >= 0 && n < LABELS.length) ? n : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static String key(boolean dot, int i) {
        return String.format("%s_%02d", dot ? "dot" : "char", i + 1);
    }

    public static int res(String key) {
        int i = index(key);
        if (i < 0) return 0;
        return key.startsWith("dot") ? DOT[i] : CHAR[i];
    }

    public static String label(String key) {
        int i = index(key);
        return i < 0 ? "이모티콘" : LABELS[i];
    }

    /** 도트 이모티콘은 확대할 때 번지지 않도록 선명하게 */
    public static Drawable drawable(Context c, String key) {
        int r = res(key);
        if (r == 0) return null;
        Drawable d = ContextCompat.getDrawable(c, r);
        if (d != null && key.startsWith("dot") && d instanceof BitmapDrawable) {
            d = d.mutate();
            ((BitmapDrawable) d).setFilterBitmap(false);
            ((BitmapDrawable) d).setAntiAlias(false);
        }
        return d;
    }
}
