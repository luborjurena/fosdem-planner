package eu.skhosting.solbosch;

import android.app.*;
import android.content.res.Configuration;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.location.Location;
import android.os.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.webkit.*;
import android.widget.*;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.*;
import java.util.*;
import java.time.*;
import java.util.concurrent.*;
import eu.skhosting.solbosch.Program.Talk;

public class MainActivity extends Activity {
    private TextView nowButton, planTools, changeNotice;
    JSONObject lineColors = new JSONObject();
    private PlanOptions options;
    private AppSettings settings;
    private CampusLocation campusLocation;
    private TextView buildingWalk;
    private JSONObject walkingTimes = new JSONObject();
    private ArrayAdapter<String> buildingPicker;
    private int positionRevision;
    private int timeFilter;
    private JSONObject walking = new JSONObject();

    RadioGroup intervalChoices(int[] values, int selection, boolean seconds) {
        RadioGroup group = new RadioGroup(this);
        if (seconds) group.setOrientation(LinearLayout.HORIZONTAL);
        for (int value : values) {
            RadioButton radio = new RadioButton(this);
            radio.setId(View.generateViewId());
            radio.setTag(value);
            radio.setText(value == 0 ? "Off" : value + (seconds ? " s" : " minutes"));
            radio.setTextColor(ink);
            if (seconds) group.addView(radio,weight());
            else group.addView(radio);
            if (value == selection) group.check(radio.getId());
        }
        if (group.getCheckedRadioButtonId() == View.NO_ID) group.check(group.getChildAt(0).getId());
        return group;
    }

    static int selectedInterval(RadioGroup group) {
        return (int) group.findViewById(group.getCheckedRadioButtonId()).getTag();
    }

    private void chooseWindow() {
        String[] labels = conferenceDay(brusselsTime())
                ? new String[]{"All times", "Happening now", "Starting within 15 min", "Jump to current time"}
                : new String[]{"All times", "Happening now", "Starting within 15 min"};
        new AlertDialog.Builder(this).setTitle("Brussels time")
                .setSingleChoiceItems(labels,timeFilter,(dialog,choice) -> {
                    dialog.dismiss();
                    timeFilter = choice == 3 ? 0 : choice;
                    if (choice == 3) jumpToNow();
                    else {
                        if (conferenceDay(brusselsTime())) day = brusselsTime().getDayOfMonth();
                        anchor = null;
                        update();
                        list.setSelection(0);
                    }
                }).show();
    }

    void exportPlan() {
        Intent create = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("text/calendar").putExtra(Intent.EXTRA_TITLE,"FOSDEM-2027.ics");
        try { startActivityForResult(create, 27); }
        catch (ActivityNotFoundException e) { Toast.makeText(this,"File picker unavailable",Toast.LENGTH_LONG).show(); }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request,result,data);
        if (request!=27 || result!=RESULT_OK || data==null || data.getData()==null) return;
        Uri target = data.getData();
        worker.execute(() -> {
            try {
                Set<String> ids = prefs.getStringSet("saved",Collections.emptySet());
                List<Talk> plan = new ArrayList<>();
                for (Talk t : store.load()) if (ids.contains(t.id)) plan.add(t);
                if (plan.isEmpty()) throw new IOException();
                byte[] bytes = PlanCalendar.export(plan,Instant.now()).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                try (OutputStream output = getContentResolver().openOutputStream(target,"wt")) {
                    if (output == null) throw new IOException();
                    output.write(bytes);
                }
                runOnUiThread(() -> Toast.makeText(this,"Exported " + plan.size() + " talks",Toast.LENGTH_SHORT).show());
            } catch (IOException | RuntimeException e) {
                runOnUiThread(() -> Toast.makeText(this,"Calendar export failed",Toast.LENGTH_LONG).show());
            }
        });
    }

    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(code,permissions,results);
        if (code == CampusLocation.REQUEST && !campusLocation.permissionResult()) settings.locationDenied();
        if (code==17 && (results.length==0 || results[0]!=android.content.pm.PackageManager.PERMISSION_GRANTED))
            options.notificationSettings();
    }

    private void readChanges() {
        String changes = prefs.getString("planChanges","");
        if (changes.isEmpty()) return;
        new AlertDialog.Builder(this).setTitle("Changes to my plan").setMessage(changes)
                .setPositiveButton("Mark as read",(d,w) -> {
                    if (changes.equals(prefs.getString("planChanges",""))) prefs.edit().remove("planChanges").apply();
                    update();
                }).setNegativeButton("Close",null).show();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (PlanAlerts.OPEN.equals(intent.getAction())) {
            navigate(PLAN,"");
            readChanges();
        }
    }

    private ZonedDateTime anchor;
    private long stoppedAt;
    private final ArrayList<Integer> history = new ArrayList<>();
    private String pendingStop = "";
    private android.window.OnBackInvokedCallback backCallback;

    private ZonedDateTime brusselsTime() {
        return ZonedDateTime.now(Program.BRUSSELS);
    }

    private boolean conferenceDay(ZonedDateTime time) {
        return time.getYear() == 2027 && time.getMonthValue() == 1
                && (time.getDayOfMonth() == 30 || time.getDayOfMonth() == 31);
    }

    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            ZonedDateTime now = brusselsTime();
            planNow.setVisibility(conferenceDay(now) ? View.VISIBLE : View.GONE);
            if (tab == SCHEDULE && timeFilter != 0) {
                if (conferenceDay(now)) day = now.getDayOfMonth();
                update();
            }
            if (tab == PLAN) update();
            if (tab <= PLAN && (conferenceDay(now) || anchor != null)) adapter.notifyDataSetChanged();
            root.postDelayed(this, 60000 - System.currentTimeMillis() % 60000);
        }
    };

    private void jumpToNow() {
        ZonedDateTime now = brusselsTime();
        if (!conferenceDay(now)) return;
        root.requestFocus();
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(), 0);
        if (tab == PLAN) conflictsOnly = false;
        if (tab == SCHEDULE) {
            day = now.getDayOfMonth();
            room = "";
            track = "";
            search.setText("");
        }
        anchor = now;
        update();
        scrollToAnchor();
    }

    private void scrollToAnchor() {
        if (anchor == null || visible.isEmpty()) return;
        int first = 0;
        while (first < visible.size() && !visible.get(first).end.isAfter(anchor)) first++;
        list.setSelection(Math.min(first, visible.size() - 1));
    }

    @Override protected void onStart() {
        super.onStart();
        foreground = true;
        startMap();
        clockTick.run();
        if (tab == TRANSIT) board.start();
        if (stoppedAt != 0 && SystemClock.elapsedRealtime() - stoppedAt >= 300000) {
            if ((tab == PLAN && !conflictsOnly) || (tab == SCHEDULE && track.isEmpty() && search.length() == 0)) jumpToNow();
            sync();
        }
    }

    @Override protected void onStop() {
        foreground = false;
        stopMap();
        root.removeCallbacks(clockTick);
        board.stopUpdates();
        stoppedAt = SystemClock.elapsedRealtime();
        super.onStop();
    }

    boolean dark;
    int accent, ink, muted, surface, tint, warning, conflictBackground, teal;
    private static final int SCHEDULE = 0, PLAN = 1, MAP = 2;
    private final Agenda agenda = new Agenda();
    private final int[] positions = new int[2], offsets = new int[2];
    private final ZonedDateTime[] anchors = new ZonedDateTime[2];
    private final boolean[] visited = new boolean[2];
    private boolean conflictsOnly, initialized, typing;
    private TextView clear, allPlan, clashes, planNow, emptyTitle, emptyAction;
    private LinearLayout planFilters, undoBar;
    private String removed;
    private final Runnable hideUndo = () -> {
        undoBar.setVisibility(View.GONE);
        removed = null;
    };
    private static final int[] NAV_ICONS = {R.drawable.ic_schedule, R.drawable.ic_bookmark,
            R.drawable.ic_map, R.drawable.ic_transit};
    private static final String[] TITLES = {"FOSDEM 2027","My plan","Campus map","Departures"};
    private ScheduleStore store;
    private String room = "", focusedBuilding = "", openBuilding = "";
    private TextView scope, buildings;
    private AlertDialog buildingDialog;
    private LinearLayout roomRows, buildingDates;
    private int buildingDay = 30;
    private boolean offline;

    @Override protected void attachBaseContext(Context base) {
        int mode = base.getSharedPreferences("planner", MODE_PRIVATE).getInt("theme", 0);
        Configuration config = new Configuration(base.getResources().getConfiguration());
        if (mode != 0) {
            int night = mode == 2 ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
            config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | night;
            base = base.createConfigurationContext(config);
        }
        super.attachBaseContext(base);
    }

    private void applyTheme() {
        dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        setTheme(dark ? android.R.style.Theme_Material_NoActionBar
                : android.R.style.Theme_Material_Light_NoActionBar);
        accent = dark ? 0xffcbb5ff : 0xff5128a0;
        ink = dark ? 0xfff6f1ff : 0xff241a39;
        muted = dark ? 0xffc2b9d1 : 0xff685f7b;
        surface = dark ? 0xff241f32 : Color.WHITE;
        tint = dark ? 0xff3b2e55 : 0xffefe9fc;
        warning = dark ? 0xffffa7ba : 0xffa92246;
        conflictBackground = dark ? 0xff482431 : 0xffffe8ed;
        teal = dark ? 0xff70ead1 : 0xff006456;
    }

    private void chooseTheme() {
        int mode = prefs.getInt("theme", 0);
        new AlertDialog.Builder(this).setTitle("Appearance")
                .setSingleChoiceItems(new String[]{"System default", "Light", "Dark"}, mode, (dialog, index) -> {
                    dialog.dismiss();
                    if (index != mode) {
                        prefs.edit().putInt("theme", index).apply();
                        recreate();
                    }
                }).show();
    }

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private List<Talk> talks = new ArrayList<>();
    private List<Talk> visible = Collections.emptyList();
    private final Set<String> saved = new HashSet<>();

    private final List<TextView> tabs = new ArrayList<>();
    private SharedPreferences prefs;
    private LinearLayout root, filters, days;
    private FrameLayout content;
    private ListView list;
    private TextView title, status, trackButton;
    private EditText search;
    private WebView map;
    private int tab = SCHEDULE, day = 30;
    private String track = "";
    private boolean syncing;

    Drawable icon(int id, int color, int size) {
        Drawable drawable = getDrawable(id).mutate();
        drawable.setBounds(0,0,dp(size),dp(size));
        drawable.setTint(color);
        return drawable;
    }

    private TextView iconButton(int id, String description, Runnable click) {
        TextView item = button("",click);
        item.setContentDescription(description);
        item.setPadding(dp(13),0,dp(13),0);
        item.setCompoundDrawables(icon(id,accent,22),null,null,null);
        item.setMinWidth(dp(48));
        return item;
    }

    private void selected(TextView control, boolean enabled) {
        control.setSelected(enabled);
        control.setTextColor(enabled ? surface : accent);
        round(control,enabled ? accent : tint,12);
    }

    int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }
    LinearLayout row() {
        LinearLayout layout = new LinearLayout(this);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }
    LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, -2, 1);
    }
    TextView label(String value, int size, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextColor(color);
        text.setTextSize(size);
        text.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL);
        return text;
    }
    void round(View view, int color, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(radius));
        view.setBackground(background);
    }
    TextView button(String value, Runnable action) {
        TextView text = label(value, 14, accent, true);
        text.setGravity(Gravity.CENTER);
        text.setMinHeight(dp(48));
        text.setPadding(dp(10), 0, dp(10), 0);
        text.setOnClickListener(v -> action.run());
        text.setFocusable(true);
        text.setForeground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x285e36b8),null,
                new android.graphics.drawable.ColorDrawable(Color.WHITE)));
        return text;
    }
    @Override public void onCreate(Bundle state) {
        applyTheme();
        super.onCreate(state);
        store = new ScheduleStore(this);
        prefs = getSharedPreferences("planner", MODE_PRIVATE);
        try { lineColors = new JSONObject(TextFiles.read(getAssets().open("line-colors.json"))); }
        catch (IOException | JSONException ignored) { }
        campusLocation = new CampusLocation(this, prefs, this::showPosition);
        settings = new AppSettings(this, campusLocation);
        options = new PlanOptions(this,prefs);
        saved.addAll(prefs.getStringSet("saved", Collections.emptySet()));
        root = column();
        root.setBackgroundColor(dark ? 0xff14111d : 0xfff7f6fb);
        getWindow().getDecorView().setSystemUiVisibility(dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        setContentView(root);
        LinearLayout header = row();
        header.setPadding(dp(16), dp(8), dp(4), dp(10));
        LinearLayout heading = column();
        title = label("FOSDEM 2027", 25, ink, true);
        status = label("Brussels · 30–31 January", 13, muted, false);
        title.setMaxLines(1);
        title.setAutoSizeTextTypeUniformWithConfiguration(17,25,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        heading.addView(title);
        heading.addView(status);
        header.addView(heading, weight());
        refresh = iconButton(R.drawable.ic_refresh, "Refresh schedule", () -> {
            if (tab == TRANSIT || tab == MAP) board.refreshTransit(true);
            else sync();
        });
        header.addView(refresh);
        planTools = button("Options", () -> options.show(agenda.personal(false,null)));
        planTools.setContentDescription("Reminders, change notifications and calendar export");
        header.addView(planTools);
        header.addView(iconButton(dark ? R.drawable.ic_sun : R.drawable.ic_moon,
                "Appearance", this::chooseTheme));
        header.addView(iconButton(R.drawable.ic_info, getString(R.string.settings_info), settings::show));
        root.addView(header);
        filters = column();
        filters.setPadding(dp(16), 0, dp(16), dp(6));
        LinearLayout searchRow = row();
        LinearLayout queryBox = row();
        round(queryBox,surface,13);
        search = new EditText(this);
        search.setBackground(null);
        search.setCompoundDrawables(icon(R.drawable.ic_search,muted,20),null,null,null);
        search.setCompoundDrawablePadding(dp(8));
        clear = iconButton(R.drawable.ic_clear,"Clear search", () -> search.setText(""));
        clear.setVisibility(View.GONE);
        search.setHint("Talks, speakers, rooms");
        search.setSingleLine();
        search.setTextSize(15);
        search.setTextColor(ink);
        search.setHintTextColor(muted);
        search.setPadding(dp(14), 0, dp(8), 0);

        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        search.setOnEditorActionListener((v,id,event) -> {
            root.requestFocus();
            getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(),0);
            return true;
        });
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s,int a,int b,int c) {}
            public void onTextChanged(CharSequence s,int a,int b,int c) {
                clear.setVisibility(s.length()==0 ? View.GONE : View.VISIBLE);
                if (tab != SCHEDULE) return;
                anchor = null;
                update();
                list.setSelection(0);
            }
            public void afterTextChanged(android.text.Editable s) {}
        });
        queryBox.addView(search,new LinearLayout.LayoutParams(0,dp(48),1));
        queryBox.addView(clear);
        searchRow.addView(queryBox,weight());
        trackButton = button("Tracks", this::chooseTrack);
        trackButton.setCompoundDrawables(icon(R.drawable.ic_filter,accent,19),null,null,null);
        trackButton.setCompoundDrawablePadding(dp(5));
        trackButton.setPadding(dp(10),0,dp(4),0);
        searchRow.addView(trackButton);
        filters.addView(searchRow);
        days = row();
        days.setPadding(0, dp(10), 0, 0);
        days.addView(button("Sat 30 Jan", () -> selectDay(30)), weight());
        days.addView(button("Sun 31 Jan", () -> selectDay(31)), weight());
        nowButton = button("Time ▾", this::chooseWindow);
        days.addView(nowButton);
        filters.addView(days);
        ((LinearLayout.LayoutParams)days.getChildAt(1).getLayoutParams()).leftMargin=dp(6);
        scope = button("", () -> {
            room = "";
            track = "";
            selectDay(day);
        });
        LinearLayout.LayoutParams scopeParams = new LinearLayout.LayoutParams(-1,-2);
        scopeParams.topMargin = dp(6);
        filters.addView(scope,scopeParams);
        scope.setMaxLines(2);
        scope.setGravity(Gravity.CENTER_VERTICAL);
        round(scope,tint,10);
        scope.setEllipsize(android.text.TextUtils.TruncateAt.END);
        scope.setCompoundDrawables(null,null,icon(R.drawable.ic_clear,accent,18),null);
        root.addView(filters);
        planFilters = row();
        planFilters.setPadding(dp(16),0,dp(16),dp(6));
        allPlan = button("All saved", () -> filterPlan(false));
        clashes = button("Overlaps", () -> filterPlan(true));
        planNow = button("Now", this::jumpToNow);
        planFilters.addView(allPlan, weight());
        LinearLayout.LayoutParams clashParams = weight();
        clashParams.leftMargin = dp(6);
        planFilters.addView(clashes, clashParams);
        planFilters.addView(planNow);
        planNow.setVisibility(View.GONE);
        root.addView(planFilters);
        changeNotice = button("Changes to my plan  ›", this::readChanges);
        round(changeNotice,conflictBackground,10);
        changeNotice.setTextColor(warning);
        root.addView(changeNotice);
        buildings = button("Buildings & tracks  ▾", this::chooseBuilding);
        round(buildings, tint, 12);
        fleet = new LiveVehicles(this,prefs);
        mapControls = row();
        mapControls.setPadding(dp(12),0,dp(12),dp(8));
        mapControls.addView(buildings, weight());
        LinearLayout.LayoutParams liveParams = weight();
        liveParams.leftMargin = dp(6);
        mapControls.addView(fleet.live, liveParams);
        root.addView(mapControls);
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1,0,1));
        list = new ListView(this);
        list.setDivider(null);
        list.setPadding(dp(14), 0, dp(14), dp(8));
        list.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        list.setClipToPadding(false);
        list.setAdapter(adapter);
        list.setOnItemClickListener((v,view,index,id) -> details(visible.get(index)));
        content.addView(list);
        LinearLayout empty = column();
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(24),0,dp(24),0);
        emptyTitle = label("",17,ink,true);
        emptyTitle.setGravity(Gravity.CENTER);
        emptyTitle.setPadding(0,0,0,dp(16));
        empty.addView(emptyTitle);
        emptyAction = button("", () -> {
            if (talks.isEmpty()) sync();
            else if (tab == PLAN) navigate(SCHEDULE,"");
            else resetFilters();
        });
        round(emptyAction,tint,12);
        empty.addView(emptyAction);
        content.addView(empty);
        list.setEmptyView(empty);
        board = new TransitBoard(this,prefs,status,this::showStop);
        content.addView(board);
        undoBar = row();
        undoBar.setBackgroundColor(ink);
        undoBar.setPadding(dp(16),0,dp(8),0);
        undoBar.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        undoBar.addView(label("Removed from plan",15,surface,false),weight());
        TextView undo = button("Undo",() -> {
            if (removed != null) {
                saved.add(removed);
                persistPlan();
            }
            hideUndo.run();
        });
        undo.setTextColor(surface);
        undoBar.addView(undo);
        undoBar.setVisibility(View.GONE);
        root.addView(undoBar);
        LinearLayout navigation = row();
        navigation.setBackgroundColor(surface);
        for (String name : new String[]{"Schedule", "My plan", "Map", "Transit"}) {
            int index = tabs.size();
            TextView item = button(name, () -> {
                if (index != tab) navigate(index,"");
                else if (tab <= PLAN) list.smoothScrollToPosition(0);
            });
            item.setPadding(dp(2),dp(8),dp(2),dp(6));
            item.setTextSize(13);
            item.setCompoundDrawablePadding(dp(3));
            tabs.add(item);
            navigation.addView(item,weight());
        }
        root.addView(navigation);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int bottom = insets.getSystemWindowInsetBottom();
            typing = tab==SCHEDULE && (Build.VERSION.SDK_INT >= 30
                    ? insets.isVisible(WindowInsets.Type.ime()) : bottom > dp(100));
            navigation.setVisibility(typing ? View.GONE : View.VISIBLE);
            header.setVisibility(typing ? View.GONE : View.VISIBLE);
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), bottom);
            return insets;
        });
        root.setFocusableInTouchMode(true);
        if (state != null) {
            day = state.getInt("day", 30);
            track = state.getString("track", "");
            room = state.getString("room", "");
            search.setText(state.getString("query", ""));
            focusedBuilding = state.getString("focus", "");
            tab = state.getInt("tab", 0);
            if (state.containsKey("history")) history.addAll(state.getIntegerArrayList("history"));
            buildingDay = state.getInt("buildingDay",day);
            conflictsOnly = state.getBoolean("conflictsOnly");
            timeFilter = state.getInt("timeFilter");
            for (int i=0;i<2;i++) {
                visited[i]=state.getBoolean("visited"+i);
                positions[i]=state.getInt("position"+i);
                offsets[i]=state.getInt("offset"+i);
                if (state.containsKey("anchor"+i)) {
                    anchors[i] = Instant.ofEpochMilli(state.getLong("anchor"+i)).atZone(Program.BRUSSELS);
                }
            }
        }
        if (state==null && PlanAlerts.OPEN.equals(getIntent().getAction())) tab=PLAN;
        navigate(tab, focusedBuilding);
        if (state==null && PlanAlerts.OPEN.equals(getIntent().getAction())) readChanges();
        if (state != null && !state.getString("building", "").isEmpty()) {
            showBuilding(state.getString("building"), state.getInt("buildingDay"));
        }
        worker.execute(() -> {
            try {
                List<Talk> initial = store.load();
                JSONObject paths = new JSONObject(TextFiles.read(getAssets().open("walks.json")));
                runOnUiThread(() -> {
                    walking = paths;
                    if (!prefs.contains("planSnapshot")) PlanAlerts.update(this,initial,false);
                    display(initial);
                });
            } catch (Exception e) {
                android.util.Log.e("Planner", "Loading schedule", e);
            }
        });
        sync();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        rememberList();
        state.putIntegerArrayList("history",new ArrayList<>(history));
        state.putBoolean("conflictsOnly",conflictsOnly);
        for (int i=0;i<2;i++) {
            state.putBoolean("visited"+i,visited[i]);
            state.putInt("position"+i,positions[i]);
            state.putInt("offset"+i,offsets[i]);
            if (anchors[i]!=null) state.putLong("anchor"+i,anchors[i].toInstant().toEpochMilli());
        }
        state.putInt("day", day);
        state.putInt("timeFilter",timeFilter);
        state.putString("track", track);
        state.putString("room", room);
        state.putString("query", search.getText().toString());
        state.putString("focus", focusedBuilding);
        state.putInt("tab", tab);
        state.putString("building", openBuilding);
        state.putInt("buildingDay", buildingDay);
    }

    private void display(List<Talk> data) {
        if (isDestroyed()) return;
        boolean firstLoad = talks.isEmpty();
        talks = data;
        agenda.load(data,saved);
        update();
        if (firstLoad && !data.isEmpty() && tab <= PLAN) {
            if (visited[tab]) list.setSelectionFromTop(positions[tab], offsets[tab]);
            else scrollToAnchor();
        }
        if (buildingDialog != null) renderRooms();
    }

    private void sync() {
        if (syncing) return;
        syncing = true;
        if (tab <= PLAN) {
            status.setText(R.string.updating_schedule);
            if (talks.isEmpty()) update();
        }
        worker.execute(() -> {
            try {
                List<Talk> fresh = store.refresh();
                runOnUiThread(() -> {
                    syncing = false;
                    offline = false;
                    PlanAlerts.update(this,fresh,true);
                    display(fresh);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    syncing = false;
                    offline = true;
                    display(talks);
                });
            }
        });
    }

    private void selectDay(int value) {
        anchor = null;
        timeFilter = 0;
        day = value;
        update();
        list.setSelection(0);
    }
    private void resetFilters() {
        track = "";
        room = "";
        search.setText("");
        root.requestFocus();
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(),0);
        selectDay(day);
    }

    private void filterPlan(boolean only) {
        conflictsOnly = only;
        anchor = null;
        update();
        list.setSelection(0);
    }

    private void chooseTrack() {
        TreeSet<String> tracks = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Talk t : talks) tracks.add(t.track);
        LinearLayout panel = column();
        panel.setPadding(dp(18),dp(10),dp(18),0);
        EditText query = new EditText(this);
        query.setSingleLine();
        query.setHint("Find a track");
        query.setCompoundDrawables(icon(R.drawable.ic_search,muted,20),null,null,null);
        query.setCompoundDrawablePadding(dp(8));
        panel.addView(query);
        ListView options = new ListView(this);
        options.setTextFilterEnabled(false);
        ArrayAdapter<String> names = new ArrayAdapter<>(this,android.R.layout.simple_list_item_single_choice);
        options.setAdapter(names);
        options.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
        TextView noResults = label("No matching tracks",15,muted,false);
        noResults.setPadding(0,dp(12),0,dp(12));
        panel.addView(noResults);
        panel.addView(options,new LinearLayout.LayoutParams(-1,dp(360)));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Tracks · Both days")
                .setView(panel).setNegativeButton("Cancel",null).create();
        Runnable filter = () -> {
            String term = Agenda.normalize(query.getText().toString());
            names.setNotifyOnChange(false);
            names.clear();
            if (term.isEmpty()) names.add("All tracks");
            for (String name : tracks) if (Agenda.normalize(name).contains(term)) names.add(name);
            names.notifyDataSetChanged();
            options.clearChoices();
            noResults.setVisibility(names.isEmpty() ? View.VISIBLE : View.GONE);
            int selection = names.getPosition(track.isEmpty() ? "All tracks" : track);
            if (selection>=0) options.setItemChecked(selection,true);
            options.setSelection(0);
        };
        query.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s,int a,int b,int c) {}
            public void onTextChanged(CharSequence s,int a,int b,int c) { filter.run(); }
            public void afterTextChanged(android.text.Editable s) {}
        });
        options.setOnItemClickListener((v,item,index,id) -> {
            String choice = names.getItem(index);
            track = "All tracks".equals(choice) ? "" : choice;
            room = "";
            selectDay(agenda.dayForTrack(track,day));
            dialog.dismiss();
        });
        filter.run();
        dialog.show();
    }

    private void rememberList() {
        if (tab > PLAN || talks.isEmpty()) return;
        visited[tab] = true;
        anchors[tab] = anchor;
        positions[tab] = Math.max(0,list.getFirstVisiblePosition());
        offsets[tab] = list.getChildCount()==0 ? 0 : list.getChildAt(0).getTop();
    }

    private void navigate(int index, String building) {
        if (initialized) {
            rememberList();
            int previous = history.indexOf(index);
            if (previous >= 0) history.subList(previous,history.size()).clear();
            else if (tab != index) history.add(tab);
            if (index == MAP && (map == null || tab != TRANSIT)) buildingDay = day;
        }
        initialized = true;
        tab = index;
        if (map != null && (tab != MAP || !building.isEmpty())) stopMap();
        anchor = tab <= PLAN && visited[tab] ? anchors[tab] : null;
        if (tab == MAP && (!building.isEmpty() || map == null)) focusedBuilding = building;
        mapControls.setVisibility(tab == MAP ? View.VISIBLE : View.GONE);
        root.requestFocus();
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(),0);
        if (map != null && tab == MAP && !building.isEmpty()) {
            content.removeView(map);
            mapReady = false;
            map.destroy();
            map = null;
        }
        if (map != null) map.setVisibility(tab == MAP ? View.VISIBLE : View.GONE);
        filters.setVisibility(tab == SCHEDULE ? View.VISIBLE : View.GONE);
        planFilters.setVisibility(tab == PLAN ? View.VISIBLE : View.GONE);
        title.setText(TITLES[tab]);
        refresh.setContentDescription(tab == TRANSIT || tab == MAP ? "Refresh departures" : "Refresh schedule");
        board.stopUpdates();
        board.setVisibility(tab == TRANSIT ? View.VISIBLE : View.GONE);
        if (tab == TRANSIT && foreground) board.start();
        else if (syncing) status.setText(R.string.updating_schedule);
        for (int i=0;i<tabs.size();i++) {
            TextView item = tabs.get(i);
            boolean active = i == tab;
            int color = active ? accent : muted;
            item.setSelected(active);
            item.setTextColor(color);
            item.setCompoundDrawables(null,icon(i==PLAN && active ? R.drawable.ic_saved : NAV_ICONS[i],color,23),null,null);
            item.setBackgroundColor(active ? tint : surface);
        }
        update();
        if (tab == MAP && map == null) showMap(focusedBuilding);
        else if (tab == MAP) startMap();
        if (tab <= PLAN) {
            if (visited[tab]) list.setSelectionFromTop(positions[tab], offsets[tab]);
            else {
                list.setSelection(0);
                if (tab == PLAN || (track.isEmpty() && search.length()==0)) jumpToNow();
            }
        }
    }

    private void update() {
        if (Build.VERSION.SDK_INT >= 33 && (backCallback != null) != canGoBack()) updateBackHandler();
        buildings.setEnabled(!talks.isEmpty());
        planTools.setVisibility(tab==PLAN ? View.VISIBLE : View.GONE);
        changeNotice.setVisibility(tab<=PLAN && prefs.contains("planChanges") ? View.VISIBLE : View.GONE);
        if (tab > PLAN) {
            list.setVisibility(View.GONE);
            list.getEmptyView().setVisibility(View.GONE);
            if (tab == MAP) status.setText(R.string.campus_location);
            return;
        }
        scope.setVisibility(track.isEmpty() ? View.GONE : View.VISIBLE);
        scope.setText(getString(R.string.track_scope,room.isEmpty() ? getString(R.string.track) : room,track));
        scope.setContentDescription("Clear filter " + scope.getText());
        if (!talks.isEmpty() && agenda.conflictCount()==0) conflictsOnly=false;
        visible = tab==PLAN ? agenda.personal(conflictsOnly,anchor)
                : agenda.schedule(day,track,room,search.getText().toString(),anchor);
        nowButton.setText(timeFilter == 1 ? "Live ▾" : timeFilter == 2 ? "≤15 min ▾" : "Time ▾");
        selected(nowButton,timeFilter!=0);
        if (tab==SCHEDULE && timeFilter!=0) {
            ZonedDateTime now = brusselsTime();
            visible.removeIf(t -> !Agenda.inWindow(t,now,timeFilter));
        }
        if (!syncing) {
            String summary = tab==PLAN
                    ? getString(R.string.saved_summary,agenda.savedCount(),agenda.conflictCount())
                    : getResources().getQuantityString(R.plurals.talk_summary,visible.size(),visible.size());
            status.setText(offline ? getString(R.string.offline_summary,summary) : summary);
        }
        styleDays(days,timeFilter==0 ? day : 0);
        boolean filtering = tab==SCHEDULE && (!track.isEmpty() || search.length()>0);
        int other = filtering ? agenda.schedule(day==30 ? 31 : 30,track,room,
                search.getText().toString(),null).size() : 0;
        for (int i=0;i<2;i++) {
            TextView date = (TextView)days.getChildAt(i);
            String name = i==0 ? "Sat 30" : "Sun 31";
            int total = day==30+i ? visible.size() : other;
            date.setText(filtering ? name+" · "+total : name+" Jan");
            date.setContentDescription(name+" January"+(filtering ? ", "+total+" talks" : ""));
        }
        planFilters.setVisibility(tab==PLAN && agenda.savedCount()>0 ? View.VISIBLE : View.GONE);
        clashes.setText(getString(R.string.overlap_count,agenda.conflictCount()));
        clashes.setEnabled(agenda.conflictCount()>0);
        clashes.setAlpha(clashes.isEnabled() ? 1f : .55f);
        selected(allPlan,!conflictsOnly);
        selected(clashes,conflictsOnly);
        emptyTitle.setText(talks.isEmpty() ? (syncing ? "Loading schedule…" : "Schedule unavailable")
                : tab==PLAN ? "Your plan is empty"
                : timeFilter==1 ? "No matching talks in progress"
                : timeFilter==2 ? "No matching talks starting in the next 15 minutes"
                : "No talks match these filters");
        emptyAction.setVisibility(talks.isEmpty() && syncing ? View.GONE : View.VISIBLE);
        emptyAction.setText(talks.isEmpty() ? "Try again" : tab==PLAN ? "Browse schedule" : "Clear filters");
        adapter.notifyDataSetChanged();
    }

    private void persistPlan() {
        prefs.edit().putStringSet("saved",new HashSet<>(saved)).apply();
        agenda.rebuildPlan(saved);
        PlanAlerts.update(this,talks,false);
        PlanAlerts.configure(this);
        update();
    }

    void toggle(Talk talk) {
        root.removeCallbacks(hideUndo);
        if (saved.remove(talk.id)) {
            removed = talk.id;
            undoBar.setVisibility(View.VISIBLE);
            root.postDelayed(hideUndo,6000);
        } else {
            hideUndo.run();
            saved.add(talk.id);
        }
        persistPlan();
    }

    private final BaseAdapter adapter = new BaseAdapter() {
        public int getCount() { return visible.size(); }
        public Talk getItem(int i) { return visible.get(i); }
        public long getItemId(int i) { return i; }
        public View getView(int i, View old, ViewGroup parent) {
            Talk t = getItem(i);
            TalkRow row = old instanceof TalkRow ? (TalkRow)old : new TalkRow(MainActivity.this);
            boolean newDay = tab==PLAN && (i==0 || !getItem(i-1).start.toLocalDate().equals(t.start.toLocalDate()));
            row.bind(t,newDay,agenda.conflicts(t),saved.contains(t.id),brusselsTime());
            Talk from = tab == PLAN ? agenda.previous(t) : null;
            JSONObject distances = from == null ? null : walking.optJSONObject(from.building);
            row.transfer(from,t,distances == null ? 0 : distances.optInt(t.building));
            return row;
        }
    };

    private void details(Talk t) {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = column();
        round(sheet,surface,22);
        sheet.setPadding(dp(18),dp(10),dp(18),dp(12));
        LinearLayout top = row();
        String dayName = t.start.getDayOfMonth()==30 ? "Sat 30 Jan" : "Sun 31 Jan";
        top.addView(label(dayName+"   ·   "+t.time(),15,accent,true),weight());
        top.addView(iconButton(R.drawable.ic_clear,"Close",dialog::dismiss));
        sheet.addView(top);
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = column();
        body.setPadding(0,0,dp(4),dp(12));
        body.addView(label(t.title,21,ink,true));
        TextView metadata = label((t.speaker.isEmpty() ? "" : t.speaker+"\n")+t.track,15,muted,false);
        metadata.setPadding(0,dp(8),0,dp(12));
        body.addView(metadata);
        TextView location = button(t.room+"   ·   Map", () -> {
            dialog.dismiss();
            showTalkMap(t);
        });
        location.setGravity(Gravity.CENTER_VERTICAL);
        location.setCompoundDrawables(icon(R.drawable.ic_pin,accent,20),null,icon(R.drawable.ic_arrow,accent,20),null);
        location.setCompoundDrawablePadding(dp(6));
        round(location,tint,12);
        body.addView(location);
        for (Talk other : agenda.overlaps(t)) {
            TextView compare = button("Overlaps " + other.time() + "  ·  " + other.room + "\n" + other.title, () -> {
                dialog.dismiss();
                details(other);
            });
            compare.setTextColor(warning);
            compare.setGravity(Gravity.CENTER_VERTICAL);
            compare.setPadding(dp(12),dp(10),dp(12),dp(10));
            compare.setCompoundDrawables(null,null,icon(R.drawable.ic_arrow,warning,19),null);
            compare.setCompoundDrawablePadding(dp(8));
            round(compare,conflictBackground,12);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1,-2);
            params.topMargin = dp(8);
            body.addView(compare,params);
        }
        TextView description = label(t.description,16,ink,false);
        description.setPadding(0,dp(16),0,0);
        description.setLineSpacing(0,1.14f);
        description.setTextIsSelectable(true);
        body.addView(description);
        scroll.addView(body);
        sheet.addView(scroll,new LinearLayout.LayoutParams(-1,-2,1));
        LinearLayout footer = row();
        footer.setPadding(0,dp(8),0,0);
        footer.addView(button("Event page ↗", () -> open(t.url)),weight());
        boolean added = saved.contains(t.id);
        TextView action = button(added ? "Remove" : "Save to plan", () -> {
            dialog.dismiss();
            toggle(t);
        });
        action.setTextColor(added ? warning : surface);
        round(action,added ? conflictBackground : accent,12);
        footer.addView(action,weight());
        sheet.addView(footer);
        dialog.setContentView(sheet);
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        dialog.setCanceledOnTouchOutside(true);
        dialog.show();
        window.setLayout(Math.min(dp(560),root.getWidth()-dp(24)),ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    void open(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url))); }
        catch (ActivityNotFoundException e) { Toast.makeText(this,url,Toast.LENGTH_LONG).show(); }
    }

    private void styleDays(LinearLayout buttons, int date) {
        for (int i=0;i<2;i++) {
            TextView item = (TextView)buttons.getChildAt(i);
            selected(item,date == 30+i);
        }
    }

    private void showTalkMap(Talk talk) {
        navigate(MAP, talk.building);
        buildingDay = talk.start.getDayOfMonth();
    }

    private void updateWalkingTimes(JSONObject times) {
        walkingTimes = times;
        if (buildingPicker != null) buildingPicker.notifyDataSetChanged();
        updateBuildingWalk();
    }

    private void updateBuildingWalk() {
        if (buildingWalk == null) return;
        String summary = walkingTimes.optString(openBuilding);
        buildingWalk.setVisibility(summary.isEmpty() ? View.GONE : View.VISIBLE);
        buildingWalk.setText(summary.isEmpty() ? "" : getString(R.string.walk_from_here, summary));
    }

    private void chooseBuilding() {
        Set<String> names = new TreeSet<>();
        for (Talk talk : talks) names.add(talk.building);
        buildingPicker = new ArrayAdapter<String>(this, android.R.layout.select_dialog_item, new ArrayList<>(names)) {
            @Override public View getView(int position, View recycled, ViewGroup parent) {
                TextView row = (TextView) super.getView(position, recycled, parent);
                String name = getItem(position);
                String title = "J".equals(name) ? "J · Janson" : name;
                String summary = walkingTimes.optString(name);
                row.setText(summary.isEmpty() ? title : getString(R.string.building_with_walk, title, summary));
                row.setTextSize(16);
                return row;
            }
        };
        new AlertDialog.Builder(this).setTitle("Buildings with talks")
                .setAdapter(buildingPicker, (dialog, index) -> showBuilding(buildingPicker.getItem(index), buildingDay))
                .setOnDismissListener(dialog -> buildingPicker = null).show();
    }

    private void showBuilding(String name, int date) {
        if (buildingDialog != null) return;
        openBuilding = name;
        buildingDay = date;
        LinearLayout panel = column();
        panel.setPadding(dp(18), dp(12), dp(18), 0);
        buildingWalk = label("",15,teal,true);
        buildingWalk.setPadding(0,0,0,dp(10));
        panel.addView(buildingWalk);
        if ("H".equals(name)) {
            TextView entrances = label(getString(R.string.h_entrances), 14, muted, false);
            entrances.setPadding(0, 0, 0, dp(10));
            panel.addView(entrances);
        }
        updateBuildingWalk();
        LinearLayout dates = row();
        for (int dateIndex : new int[]{30, 31}) {
            dates.addView(button(dateIndex == 30 ? "Sat 30 Jan" : "Sun 31 Jan", () -> {
                buildingDay = dateIndex;
                renderRooms();
            }), weight());
        }
        ((LinearLayout.LayoutParams)dates.getChildAt(1).getLayoutParams()).leftMargin=dp(6);
        panel.addView(dates);
        ScrollView scroll = new ScrollView(this);
        roomRows = column();
        scroll.addView(roomRows);
        panel.addView(scroll, new LinearLayout.LayoutParams(-1, -2, 1));
        buildingDialog = new AlertDialog.Builder(this).setTitle("Building " + name)
                .setView(panel).setNegativeButton("Close", null)
                .setOnDismissListener(dialog -> {
                    openBuilding = "";
                    buildingDates = null;
                    buildingWalk = null;
                    roomRows = null;
                    buildingDialog = null;
                }).create();
        buildingDialog.setButton(AlertDialog.BUTTON_NEUTRAL, getString(R.string.show_entrances),
                (dialog, which) -> map.evaluateJavascript("window.showEntrances(" + JSONObject.quote(name) + ")", null));
        buildingDates = dates;
        renderRooms();
        buildingDialog.show();
        buildingDialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(mapReady);
    }


    private void renderRooms() {
        styleDays(buildingDates, buildingDay);
        roomRows.removeAllViews();
        Map<String, Map<String, List<Talk>>> rooms = new TreeMap<>();
        for (Talk talk : talks) {
            if (talk.building.equals(openBuilding) && talk.start.getDayOfMonth() == buildingDay) {
                rooms.computeIfAbsent(talk.room, key -> new LinkedHashMap<>())
                        .computeIfAbsent(talk.track, key -> new ArrayList<>()).add(talk);
            }
        }
        if (rooms.isEmpty()) {
            TextView empty = label(talks.isEmpty() && syncing ? "Loading schedule…"
                    : "No talks scheduled here on this day.", 16, muted, false);
            empty.setPadding(0, dp(24), 0, dp(24));
            roomRows.addView(empty);
        }
        rooms.forEach((location, tracks) -> {
            String headingText = location;
            if ("H".equals(openBuilding) && location.matches("H[.][12][0-9]{3}.*")) {
                headingText += " · Level " + location.charAt(2);
            }
            TextView heading = label(headingText, 15, accent, true);
            heading.setPadding(dp(4), dp(16), 0, dp(5));
            roomRows.addView(heading);
            tracks.forEach((name, sessions) -> {
                Talk first = sessions.get(0);
                Talk last = sessions.get(sessions.size() - 1);
                int count = sessions.size();
                LinearLayout item = row();
                item.setPadding(dp(12), dp(10), dp(12), dp(10));
                round(item, tint, 12);
                LinearLayout text = column();
                text.addView(label(name, 16, ink, true));
                String hours = Program.TIME.format(first.start) + " – " + Program.TIME.format(last.end);
                text.addView(label(hours + "  ·  " + count + (count == 1 ? " talk" : " talks"), 14, muted, false));
                item.addView(text, weight());
                item.addView(label("›", 24, accent, true));
                item.setOnClickListener(v -> {
                    buildingDialog.dismiss();
                    timeFilter = 0;
                    day = buildingDay;
                    room = location;
                    track = name;
                    search.setText("");
                    visited[SCHEDULE] = false;
                    navigate(SCHEDULE, "");
                });
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
                params.bottomMargin = dp(4);
                roomRows.addView(item, params);
            });
        });
        ((ScrollView) roomRows.getParent()).scrollTo(0, 0);
    }

    private static final int TRANSIT = 3;
    private TransitBoard board;
    private LiveVehicles fleet;
    private TextView refresh;
    private LinearLayout mapControls;
    private boolean foreground, mapReady;

    private void showStop(Transit.Stop stop) {
        pendingStop = stop.name();
        navigate(MAP,"");
    }

    void shareDepartures() {
        if (tab == MAP && mapReady) board.shareWith(map);
    }

    private void startMap() {
        if (!foreground || tab != MAP || !mapReady) return;
        focusStop();
        campusLocation.setVisible(true);
        shareDepartures();
        fleet.start(map);
    }

    private void stopMap() {
        campusLocation.setVisible(false);
        fleet.stop();
    }

    private void showPosition(Location fix, String status, boolean centre) {
        int revision = ++positionRevision;
        if (fix == null) updateWalkingTimes(new JSONObject());
        if (!mapReady) return;

        String point = fix == null ? "null" : "{lat:" + fix.getLatitude() + ",lng:" + fix.getLongitude()
                + ",accuracy:" + Math.max(1, Math.round(fix.getAccuracy())) + "}";
        String command = "window.showPosition(" + point + "," + JSONObject.quote(status) + "," + centre + ")";
        map.evaluateJavascript(command, value -> {
            // Callbacks from an older fix or a closed map must not restore stale estimates.
            if (revision != positionRevision || fix == null) return;
            try {
                updateWalkingTimes(new JSONObject(value == null ? "{}" : value));
            } catch (JSONException ignored) {
                updateWalkingTimes(new JSONObject());
            }
        });
    }

    private void focusStop() {
        if (tab != MAP || !mapReady || pendingStop.isEmpty()) return;
        focusedBuilding = "";
        map.evaluateJavascript("window.focusStop(" + JSONObject.quote(pendingStop) + ")",null);
        pendingStop = "";
    }

    private void showMap(String building) {
        map = new WebView(this);
        map.setBackgroundColor(surface);
        map.getSettings().setJavaScriptEnabled(true);
        map.getSettings().setAllowFileAccess(false);
        map.getSettings().setAllowContentAccess(false);
        map.getSettings().setUserAgentString("FOSDEM2027Planner/1.9 (support@skhosting.eu)");
        map.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView view, String url) {
                if (map != view) return;
                mapReady = true;
                view.evaluateJavascript("window.lineColors="+lineColors,null);
                if (buildingDialog != null) buildingDialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(true);
                startMap();
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if ("planner".equals(uri.getScheme()) && "location".equals(uri.getHost())
                        && request.hasGesture() && tab == MAP) {
                    campusLocation.locate();
                } else if ("planner".equals(uri.getScheme()) && "building".equals(uri.getHost())
                        && uri.getPathSegments().size() == 1) {
                    showBuilding(uri.getLastPathSegment(), buildingDay);
                } else if ("planner".equals(uri.getScheme()) && "stop".equals(uri.getHost())
                        && tab == MAP && uri.getPathSegments().size() == 1) {
                    for (Transit.Stop candidate : Transit.Stop.values()) {
                        if (candidate.name().equals(uri.getLastPathSegment())) {
                            board.selectStop(candidate);
                            navigate(TRANSIT, focusedBuilding);
                            break;
                        }
                    }
                } else if ("https".equals(uri.getScheme())) {
                    open(uri.toString());
                }
                return true;
            }
        });
        content.addView(map);
        map.loadUrl("file:///android_asset/map.html?theme=" + (dark ? "dark" : "light") + "#" + building);
    }
    @android.annotation.TargetApi(33)
    private void updateBackHandler() {
        if (backCallback != null) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backCallback);
            backCallback = null;
        }
        if (canGoBack()) {
            backCallback = this::goBack;
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, backCallback);
        }
    }

    private boolean canGoBack() {
        return tab != SCHEDULE || timeFilter!=0 || !track.isEmpty() || search.length()>0;
    }

    private void goBack() {
        if (tab == SCHEDULE) {
            if (typing) {
                root.requestFocus();
                getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(),0);
            } else resetFilters();
            return;
        }
        int previous = history.isEmpty() ? SCHEDULE : history.get(history.size()-1);
        navigate(previous,"");
    }

    @Override public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (Build.VERSION.SDK_INT < 33 && keyCode == KeyEvent.KEYCODE_BACK && canGoBack()
                && event.isTracking() && !event.isCanceled()) {
            goBack();
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override protected void onDestroy() {
        if (buildingDialog != null) buildingDialog.dismiss();
        root.removeCallbacks(hideUndo);
        worker.shutdownNow();
        board.destroy();
        fleet.destroy();
        if (map != null) map.destroy();
        super.onDestroy();
    }
}
