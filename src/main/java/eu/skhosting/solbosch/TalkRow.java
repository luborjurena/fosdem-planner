package eu.skhosting.solbosch;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.*;
import java.time.ZonedDateTime;
import eu.skhosting.solbosch.Program.Talk;

/** One recyclable row shared by Schedule and My plan. */
final class TalkRow extends LinearLayout {
    private final TextView start, end, room, title, speaker, track, conflict, day, live, walk;
    private final ImageButton save;
    private final GradientDrawable panel = new GradientDrawable();
    private final float density;
    private final MainActivity host;
    private Talk talk;

    TalkRow(MainActivity host) {
        super(host);
        this.host = host;
        density = getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setPadding(0,dp(4),0,dp(5));
        day = text(this,15,true);
        day.setPadding(0,dp(12),0,dp(6));
        LinearLayout row = new LinearLayout(host);
        addView(row);
        LinearLayout time = new LinearLayout(host);
        time.setOrientation(VERTICAL);
        time.setMinimumWidth(dp(49));
        time.setPadding(0,dp(13),dp(6),0);
        row.addView(time);
        start = text(time,15,true);
        end = text(time,13,false);
        end.setPadding(0,dp(2),0,0);
        live = text(time,12,true);
        live.setPadding(0,dp(6),0,0);
        live.setText(R.string.live_talk);
        FrameLayout card = new FrameLayout(host);
        panel.setCornerRadius(dp(15));
        card.setBackground(panel);
        row.addView(card,new LayoutParams(0,-2,1));
        LinearLayout body = new LinearLayout(host);
        body.setPadding(dp(13),dp(12),dp(12),dp(12));
        body.setOrientation(VERTICAL);
        card.addView(body);
        room = text(body,14,true);
        room.setPadding(0,0,dp(35),dp(6));
        room.setCompoundDrawablePadding(dp(4));
        title = text(body,17,true);
        title.setPadding(0,0,dp(18),dp(5));
        speaker = text(body,14,false);
        track = text(body,13,false);
        track.setPadding(0,dp(3),0,0);
        conflict = text(body,14,true);
        conflict.setCompoundDrawablePadding(dp(5));
        conflict.setPadding(0,dp(8),0,0);
        conflict.setText(R.string.overlapping_talk);
        walk = text(body,14,true);
        walk.setPadding(0,dp(8),0,0);
        save = new ImageButton(host);
        save.setFocusable(false);
        save.setBackgroundResource(android.R.drawable.list_selector_background);
        save.setOnClickListener(v -> host.toggle(talk));
        card.addView(save,new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.TOP|Gravity.END));
    }

    private int dp(int value) { return Math.round(density * value); }
    private TextView text(LinearLayout parent,int sp,boolean bold) {
        TextView label = new TextView(getContext());
        label.setTextSize(sp);
        if (bold) label.setTypeface(Typeface.DEFAULT_BOLD);
        parent.addView(label,new LayoutParams(-1,-2));
        return label;
    }

    void transfer(Talk from, Talk to, int metres) {
        walk.setVisibility(metres > 0 ? VISIBLE : GONE);
        if (metres <= 0) return;
        long available = java.time.Duration.between(from.end,to.start).toMinutes();
        int minutes = (int)Math.ceil(metres / 75.0) + 1;
        boolean tight = available < minutes;
        walk.setTextColor(tight ? host.warning : host.teal);
        walk.setText(from.building + " → " + to.building + " · ~" + minutes + " min walk"
                + (tight ? " · Only " + available + " min between talks" : ""));
    }

    void bind(Talk t, boolean newDay, boolean clash, boolean saved, ZonedDateTime now) {
        talk = t;
        day.setVisibility(newDay ? VISIBLE : GONE);
        day.setText(t.start.getDayOfMonth()==30 ? "Saturday, 30 January" : "Sunday, 31 January");
        day.setTextColor(host.ink);
        start.setText(Program.TIME.format(t.start));
        start.setTextColor(host.ink);
        end.setText(Program.TIME.format(t.end));
        end.setTextColor(host.muted);
        live.setVisibility(!now.isBefore(t.start) && now.isBefore(t.end) ? VISIBLE : GONE);
        live.setTextColor(host.teal);
        panel.setColor(clash ? host.conflictBackground : host.surface);
        int color = clash ? host.warning : host.accent;
        room.setTextColor(color);
        room.setCompoundDrawables(host.icon(R.drawable.ic_pin,color,16),null,null,null);
        room.setText(t.room);
        title.setText(t.title);
        title.setTextColor(host.ink);
        speaker.setText(t.speaker);
        speaker.setTextColor(host.ink);
        speaker.setVisibility(t.speaker.isEmpty() ? GONE : VISIBLE);
        track.setText(t.track);
        track.setTextColor(host.muted);
        conflict.setVisibility(clash ? VISIBLE : GONE);
        conflict.setTextColor(host.warning);
        conflict.setCompoundDrawables(host.icon(R.drawable.ic_warning,host.warning,17),null,null,null);
        save.setImageDrawable(host.icon(saved ? R.drawable.ic_saved : R.drawable.ic_bookmark,
                saved ? color : host.muted,23));
        save.setContentDescription((saved ? "Remove from plan, " : "Add to plan, ") + t.title);
    }
}
