package com.ewan.rabbittalk;

import com.google.firebase.database.DataSnapshot;

/** 메시지 한 개 */
public class Msg {
    public String key;
    public String uid;
    public String name;
    public String text;
    public String emo;
    public long ts;

    public static Msg from(DataSnapshot s) {
        Msg m = new Msg();
        m.key = s.getKey();
        m.uid = s.child("uid").getValue(String.class);
        m.name = s.child("name").getValue(String.class);
        m.text = s.child("text").getValue(String.class);
        m.emo = s.child("emo").getValue(String.class);
        Long t = s.child("ts").getValue(Long.class);
        m.ts = t == null ? System.currentTimeMillis() : t;
        return m;
    }

    public boolean isEmo() {
        return emo != null && !emo.isEmpty();
    }

    /** 알림 등에 쓰는 한 줄 요약 */
    public String preview() {
        return isEmo() ? "(이모티콘) " + Emo.label(emo) : (text == null ? "" : text);
    }
}
