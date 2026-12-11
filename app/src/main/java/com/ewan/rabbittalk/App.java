package com.ewan.rabbittalk;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;

import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

public class App extends Application {

    /** 두 사람이 함께 쓰는 대화방 이름. 바꾸면 새 대화방이 됩니다. */
    public static final String ROOM = "room1";

    public static final String CH_MSG = "msg";
    public static final String CH_SVC = "svc";

    /** 채팅 화면이 지금 보이는 중인지 (보이면 알림을 띄우지 않음) */
    public static volatile boolean chatVisible = false;

    @Override
    public void onCreate() {
        super.onCreate();
        // 오프라인일 때 보낸 메시지를 저장해 두었다가 연결되면 자동 전송
        FirebaseDatabase.getInstance().setPersistenceEnabled(true);

        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel msg = new NotificationChannel(CH_MSG, "새 메시지", NotificationManager.IMPORTANCE_HIGH);
        msg.setDescription("상대가 보낸 메시지 알림");
        nm.createNotificationChannel(msg);
        NotificationChannel svc = new NotificationChannel(CH_SVC, "실행 중 표시", NotificationManager.IMPORTANCE_MIN);
        svc.setDescription("알림을 받기 위해 실행 중임을 표시");
        svc.setShowBadge(false);
        nm.createNotificationChannel(svc);
    }

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("rabbit", MODE_PRIVATE);
    }

    public static DatabaseReference room() {
        return FirebaseDatabase.getInstance().getReference("rooms").child(ROOM);
    }
}
