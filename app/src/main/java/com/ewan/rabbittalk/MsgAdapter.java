package com.ewan.rabbittalk;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class MsgAdapter extends RecyclerView.Adapter<MsgAdapter.VH> {

    private final List<Msg> items = new ArrayList<>();
    private final String myUid;
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("a h:mm", Locale.KOREA);
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("yyyy년 M월 d일 E요일", Locale.KOREA);

    public MsgAdapter(String myUid) {
        this.myUid = myUid;
    }

    /** 새 메시지 추가 (시간 순서 유지). 추가된 위치를 돌려줌 */
    public int add(Msg m) {
        int pos = items.size();
        while (pos > 0 && items.get(pos - 1).ts > m.ts) pos--;
        items.add(pos, m);
        notifyItemInserted(pos);
        if (pos + 1 < items.size()) notifyItemChanged(pos + 1); // 날짜 구분선 갱신
        return pos;
    }

    /** 서버 시간이 확정되는 등 내용이 바뀐 경우 */
    public void update(Msg m) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).key.equals(m.key)) {
                items.remove(i);
                notifyItemRemoved(i);
                add(m);
                return;
            }
        }
    }

    public void remove(String key) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).key.equals(key)) {
                items.remove(i);
                notifyItemRemoved(i);
                return;
            }
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    @Override
    public int getItemViewType(int position) {
        return myUid.equals(items.get(position).uid) ? 0 : 1;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layout = viewType == 0 ? R.layout.item_msg_me : R.layout.item_msg_other;
        return new VH(LayoutInflater.from(parent.getContext()).inflate(layout, parent, false), viewType == 0);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        Msg m = items.get(pos);
        Msg prev = pos > 0 ? items.get(pos - 1) : null;

        boolean newDay = prev == null || !sameDay(prev.ts, m.ts);
        h.date.setVisibility(newDay ? View.VISIBLE : View.GONE);
        if (newDay) h.date.setText(dateFmt.format(m.ts));

        if (h.name != null) {
            // 같은 사람이 이어서 보낸 메시지는 이름 생략
            boolean showName = newDay || prev == null || !java.util.Objects.equals(m.uid, prev.uid);
            h.name.setVisibility(showName ? View.VISIBLE : View.GONE);
            h.name.setText(m.name == null ? "상대" : m.name);
        }

        h.time.setText(timeFmt.format(m.ts));

        if (m.isEmo()) {
            h.text.setVisibility(View.GONE);
            h.emo.setVisibility(View.VISIBLE);
            h.emo.setImageDrawable(Emo.drawable(h.itemView.getContext(), m.emo));
            h.bubble.setBackground(null);
        } else {
            h.emo.setVisibility(View.GONE);
            h.text.setVisibility(View.VISIBLE);
            h.text.setText(m.text);
            h.bubble.setBackgroundResource(h.mine ? R.drawable.bg_me : R.drawable.bg_other);
        }
    }

    private static boolean sameDay(long a, long b) {
        Calendar ca = Calendar.getInstance();
        ca.setTimeInMillis(a);
        Calendar cb = Calendar.getInstance();
        cb.setTimeInMillis(b);
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR)
                && ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR);
    }

    static class VH extends RecyclerView.ViewHolder {
        final boolean mine;
        final TextView date, name, time, text;
        final ImageView emo;
        final View bubble;

        VH(View v, boolean mine) {
            super(v);
            this.mine = mine;
            date = v.findViewById(R.id.date);
            name = v.findViewById(R.id.name); // 내 메시지에는 없음 (null)
            time = v.findViewById(R.id.time);
            text = v.findViewById(R.id.text);
            emo = v.findViewById(R.id.emo);
            bubble = v.findViewById(R.id.bubble);
        }
    }
}
