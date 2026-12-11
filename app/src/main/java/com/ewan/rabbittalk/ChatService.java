package com.ewan.rabbittalk;

import android.Manifest;
import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.os.IBinder;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.Query;

import java.util.ArrayList;
import java.util.List;

/**
 * 앱 화면을 닫아도 새 메시지를 지켜보다가 알림을 띄우는 서비스.
 * 알림창에 "토끼톡 실행 중"이 작게 떠 있는 동안 동작합니다.
 */
public class ChatService extends Service {

    public static final int ID_SVC = 1;
    public static final int ID_MSG = 2;

    private static final List<String> unread = new ArrayList<>();

    private Query query;
    private ChildEventListener listener;
    private String myUid;

    public static synchronized void clearUnread() {
        unread.clear();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        PendingIntent open = openIntent();
        Notification n = new NotificationCompat.Builder(this, App.CH_SVC)
                .setSmallIcon(R.drawable.ic_stat_rabbit)
                .setContentTitle("토끼톡 실행 중")
                .setContentText("새 메시지가 오면 알려 드려요")
                .setContentIntent(open)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .build();
        int type = Build.VERSION.SDK_INT >= 34 ? ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING : 0;
        ServiceCompat.startForeground(this, ID_SVC, n, type);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            listen(user.getUid());
        } else {
            FirebaseAuth.getInstance().signInAnonymously()
                    .addOnSuccessListener(r -> listen(r.getUser().getUid()))
                    .addOnFailureListener(e -> stopSelf());
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY; // 시스템이 서비스를 정리해도 다시 살아나도록
    }

    private void listen(String uid) {
        if (listener != null) return;
        myUid = uid;
        SharedPreferences p = App.prefs(this);
        long last = p.getLong("lastTs", 0);
        if (last == 0) {
            last = System.currentTimeMillis();
            p.edit().putLong("lastTs", last).apply();
        }

        query = App.room().child("messages").orderByChild("ts").startAt(last + 1);
        listener = new ChildEventListener() {
            @Override
            public void onChildAdded(@NonNull DataSnapshot s, @Nullable String prev) {
                handle(Msg.from(s));
            }

            @Override
            public void onChildChanged(@NonNull DataSnapshot s, @Nullable String prev) {}

            @Override
            public void onChildRemoved(@NonNull DataSnapshot s) {}

            @Override
            public void onChildMoved(@NonNull DataSnapshot s, @Nullable String prev) {}

            @Override
            public void onCancelled(@NonNull DatabaseError e) {}
        };
        query.addChildEventListener(listener);
    }

    private void handle(Msg m) {
        if (myUid.equals(m.uid)) return;  // 내가 보낸 메시지
        SharedPreferences p = App.prefs(this);
        if (m.ts <= p.getLong("lastTs", 0)) return; // 이미 알린 메시지
        p.edit().putLong("lastTs", m.ts).apply();

        if (App.chatVisible) return;       // 채팅 화면을 보고 있는 중
        notifyMsg(m);
    }

    private void notifyMsg(Msg m) {
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) return;

        String who = m.name == null ? "상대" : m.name;
        List<String> lines;
        synchronized (ChatService.class) {
            unread.add(m.preview());
            while (unread.size() > 6) unread.remove(0);
            lines = new ArrayList<>(unread);
        }

        NotificationCompat.Builder b = new NotificationCompat.Builder(this, App.CH_MSG)
                .setSmallIcon(R.drawable.ic_stat_rabbit)
                .setContentTitle(who)
                .setContentText(m.preview())
                .setContentIntent(openIntent())
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setNumber(lines.size());

        if (m.isEmo()) {
            int r = Emo.res(m.emo);
            if (r != 0) b.setLargeIcon(BitmapFactory.decodeResource(getResources(), r));
        }
        if (lines.size() > 1) {
            NotificationCompat.InboxStyle st = new NotificationCompat.InboxStyle()
                    .setBigContentTitle(who + " (" + lines.size() + ")");
            for (String l : lines) st.addLine(l);
            b.setStyle(st);
        }

        try {
            NotificationManagerCompat.from(this).notify(ID_MSG, b.build());
        } catch (SecurityException ignored) {
        }
    }

    private PendingIntent openIntent() {
        Intent i = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(this, 0, i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    @Override
    public void onDestroy() {
        if (query != null && listener != null) query.removeEventListener(listener);
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
