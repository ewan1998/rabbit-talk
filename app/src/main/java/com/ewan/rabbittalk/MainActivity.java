package com.ewan.rabbittalk;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.Query;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    private RecyclerView list;
    private EditText input;
    private View emoPanel;
    private TextView tabDot, tabChar;
    private EmoAdapter emoAdapter;
    private MsgAdapter adapter;

    private String myUid;
    private String myName;
    private boolean ready = false;

    private Query msgQuery;
    private ChildEventListener msgListener;
    private DatabaseReference presenceRef;
    private ValueEventListener presenceListener;

    private final ActivityResultLauncher<String> notifPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> startChatService());

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        list = findViewById(R.id.list);
        input = findViewById(R.id.input);
        emoPanel = findViewById(R.id.emoPanel);
        tabDot = findViewById(R.id.tabDot);
        tabChar = findViewById(R.id.tabChar);

        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        list.setLayoutManager(lm);

        RecyclerView grid = findViewById(R.id.emoGrid);
        grid.setLayoutManager(new GridLayoutManager(this, 4));
        emoAdapter = new EmoAdapter(this::sendEmo);
        grid.setAdapter(emoAdapter);

        boolean lastDot = App.prefs(this).getBoolean("emoTabDot", true);
        selectTab(lastDot);
        tabDot.setOnClickListener(v -> selectTab(true));
        tabChar.setOnClickListener(v -> selectTab(false));

        findViewById(R.id.btnEmo).setOnClickListener(v -> toggleEmoPanel());
        findViewById(R.id.btnSend).setOnClickListener(v -> sendText());
        input.setOnFocusChangeListener((v, has) -> {
            if (has) emoPanel.setVisibility(View.GONE);
        });
        input.setOnClickListener(v -> emoPanel.setVisibility(View.GONE));

        setSubtitle("연결 중…");
        signIn();
    }

    // ───────────────────────── 로그인 / 이름 ─────────────────────────

    private void signIn() {
        FirebaseAuth auth = FirebaseAuth.getInstance();
        FirebaseUser user = auth.getCurrentUser();
        if (user != null) {
            onSignedIn(user.getUid());
            return;
        }
        auth.signInAnonymously()
                .addOnSuccessListener(r -> onSignedIn(r.getUser().getUid()))
                .addOnFailureListener(e -> {
                    setSubtitle("연결 실패 — 인터넷과 Firebase 설정을 확인해 주세요");
                    Toast.makeText(this, "로그인 실패: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void onSignedIn(String uid) {
        myUid = uid;
        myName = App.prefs(this).getString("name", null);
        if (myName == null) {
            askName(true);
        } else {
            startChat();
        }
    }

    private void askName(boolean first) {
        EditText et = new EditText(this);
        et.setHint("예: 현우");
        et.setSingleLine(true);
        if (myName != null) et.setText(myName);
        FrameLayout box = new FrameLayout(this);
        int p = (int) (20 * getResources().getDisplayMetrics().density);
        box.setPadding(p, p / 2, p, 0);
        box.addView(et);

        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle(first ? "내 이름을 정해 주세요" : "내 이름 바꾸기")
                .setMessage("상대 화면에 이 이름으로 보여요.")
                .setView(box)
                .setCancelable(!first)
                .setPositiveButton("확인", null)
                .setNegativeButton(first ? null : "취소", null)
                .create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String n = et.getText().toString().trim();
            if (n.isEmpty()) {
                et.setError("이름을 입력해 주세요");
                return;
            }
            myName = n;
            App.prefs(this).edit().putString("name", n).apply();
            d.dismiss();
            if (first) startChat();
            else if (presenceRef != null) presenceRef.child(myUid).child("name").setValue(n);
        }));
        d.show();
    }

    // ───────────────────────── 채팅 시작 ─────────────────────────

    private void startChat() {
        ready = true;
        adapter = new MsgAdapter(myUid);
        list.setAdapter(adapter);

        DatabaseReference room = App.room();
        msgQuery = room.child("messages").orderByChild("ts").limitToLast(300);
        msgListener = new ChildEventListener() {
            @Override
            public void onChildAdded(@NonNull DataSnapshot s, @Nullable String prev) {
                int pos = adapter.add(Msg.from(s));
                if (pos >= adapter.getItemCount() - 2) list.scrollToPosition(adapter.getItemCount() - 1);
            }

            @Override
            public void onChildChanged(@NonNull DataSnapshot s, @Nullable String prev) {
                adapter.update(Msg.from(s));
            }

            @Override
            public void onChildRemoved(@NonNull DataSnapshot s) {
                adapter.remove(s.getKey());
            }

            @Override
            public void onChildMoved(@NonNull DataSnapshot s, @Nullable String prev) {}

            @Override
            public void onCancelled(@NonNull DatabaseError e) {
                setSubtitle("읽기 실패 — Firebase 규칙을 확인해 주세요");
            }
        };
        msgQuery.addChildEventListener(msgListener);

        presenceRef = room.child("presence");
        presenceListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot s) {
                showPeerStatus(s);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError e) {}
        };
        presenceRef.addValueEventListener(presenceListener);
        goOnline();

        // 알림 권한(안드로이드 13 이상) → 알림 서비스 시작
        if (App.prefs(this).getBoolean("notify", true)) {
            if (Build.VERSION.SDK_INT >= 33
                    && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
            } else {
                startChatService();
            }
        }
    }

    private void startChatService() {
        ContextCompat.startForegroundService(this, new Intent(this, ChatService.class));
    }

    // ───────────────────────── 접속 상태 ─────────────────────────

    private void goOnline() {
        if (!ready || presenceRef == null) return;
        DatabaseReference me = presenceRef.child(myUid);
        Map<String, Object> off = new HashMap<>();
        off.put("online", false);
        off.put("lastSeen", ServerValue.TIMESTAMP);
        me.onDisconnect().updateChildren(off); // 앱이 갑자기 꺼지거나 인터넷이 끊겨도 '접속 안 함'으로

        Map<String, Object> on = new HashMap<>();
        on.put("name", myName);
        on.put("online", true);
        on.put("lastSeen", ServerValue.TIMESTAMP);
        me.updateChildren(on);
    }

    private void goOffline() {
        if (!ready || presenceRef == null) return;
        Map<String, Object> off = new HashMap<>();
        off.put("online", false);
        off.put("lastSeen", ServerValue.TIMESTAMP);
        presenceRef.child(myUid).updateChildren(off);
    }

    private void showPeerStatus(DataSnapshot all) {
        DataSnapshot peer = null;
        long best = -1;
        for (DataSnapshot c : all.getChildren()) {
            if (myUid.equals(c.getKey())) continue;
            Long ls = c.child("lastSeen").getValue(Long.class);
            long v = ls == null ? 0 : ls;
            if (Boolean.TRUE.equals(c.child("online").getValue(Boolean.class))) v = Long.MAX_VALUE;
            if (v > best) {
                best = v;
                peer = c;
            }
        }
        if (peer == null) {
            setSubtitle("상대가 아직 들어오지 않았어요");
            return;
        }
        String name = peer.child("name").getValue(String.class);
        if (name == null) name = "상대";
        if (best == Long.MAX_VALUE) {
            setSubtitle("● " + name + " 접속 중");
        } else {
            String when = new SimpleDateFormat("M/d a h:mm", Locale.KOREA).format(best);
            setSubtitle(name + " · 마지막 접속 " + when);
        }
    }

    private void setSubtitle(String s) {
        if (getSupportActionBar() != null) getSupportActionBar().setSubtitle(s);
    }

    // ───────────────────────── 보내기 ─────────────────────────

    private void sendText() {
        String t = input.getText().toString().trim();
        if (t.isEmpty() || !ready) return;
        Map<String, Object> m = baseMsg();
        m.put("text", t);
        App.room().child("messages").push().setValue(m);
        input.setText("");
    }

    private void sendEmo(String key) {
        if (!ready) return;
        Map<String, Object> m = baseMsg();
        m.put("emo", key);
        App.room().child("messages").push().setValue(m);
    }

    private Map<String, Object> baseMsg() {
        Map<String, Object> m = new HashMap<>();
        m.put("uid", myUid);
        m.put("name", myName);
        m.put("ts", ServerValue.TIMESTAMP);
        return m;
    }

    // ───────────────────────── 이모티콘 패널 ─────────────────────────

    private void toggleEmoPanel() {
        if (emoPanel.getVisibility() == View.VISIBLE) {
            emoPanel.setVisibility(View.GONE);
        } else {
            InputMethodManager imm = getSystemService(InputMethodManager.class);
            imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
            input.clearFocus();
            emoPanel.setVisibility(View.VISIBLE);
            if (adapter != null && adapter.getItemCount() > 0)
                list.postDelayed(() -> list.scrollToPosition(adapter.getItemCount() - 1), 150);
        }
    }

    private void selectTab(boolean dot) {
        emoAdapter.setDot(dot);
        int on = ContextCompat.getColor(this, R.color.pink_dark);
        int off = Color.parseColor("#B8A9AE");
        tabDot.setTextColor(dot ? on : off);
        tabChar.setTextColor(dot ? off : on);
        App.prefs(this).edit().putBoolean("emoTabDot", dot).apply();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (emoPanel.getVisibility() == View.VISIBLE) {
            emoPanel.setVisibility(View.GONE);
            return;
        }
        super.onBackPressed();
    }

    // ───────────────────────── 화면 상태 ─────────────────────────

    @Override
    protected void onStart() {
        super.onStart();
        App.chatVisible = true;
        NotificationManagerCompat.from(this).cancel(ChatService.ID_MSG);
        ChatService.clearUnread();
        goOnline();
    }

    @Override
    protected void onStop() {
        App.chatVisible = false;
        goOffline();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (msgQuery != null && msgListener != null) msgQuery.removeEventListener(msgListener);
        if (presenceRef != null && presenceListener != null) presenceRef.removeEventListener(presenceListener);
        super.onDestroy();
    }

    // ───────────────────────── 메뉴 ─────────────────────────

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main, menu);
        menu.findItem(R.id.m_notify).setChecked(App.prefs(this).getBoolean("notify", true));
        return true;
    }

    @SuppressLint("BatteryLife")
    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.m_name) {
            if (ready) askName(false);
            return true;
        } else if (id == R.id.m_notify) {
            boolean on = !item.isChecked();
            item.setChecked(on);
            App.prefs(this).edit().putBoolean("notify", on).apply();
            if (on) startChatService();
            else stopService(new Intent(this, ChatService.class));
            Toast.makeText(this, on ? "알림을 켰어요" : "알림을 껐어요", Toast.LENGTH_SHORT).show();
            return true;
        } else if (id == R.id.m_battery) {
            PowerManager pm = getSystemService(PowerManager.class);
            if (pm.isIgnoringBatteryOptimizations(getPackageName())) {
                Toast.makeText(this, "이미 배터리 최적화가 해제되어 있어요", Toast.LENGTH_SHORT).show();
            } else {
                startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName())));
            }
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
