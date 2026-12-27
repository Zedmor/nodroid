package org.nodroid.search;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Build;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;

public final class MainActivity extends Activity {
    private static final int BG = 0xff111416, PANEL = 0xff1c2124, LINE = 0xff353d41;
    private static final int INK = 0xfff3f6f3, MUTED = 0xffaab6b9, MINT = 0xff9af2cb;
    private final Map<String, ResolveInfo> apps = new TreeMap<>();
    private SearchEngine.Index index;
    private SharedPreferences prefs;
    private String program, query = "", prompt = "";
    private LinearLayout results;
    private EditText search, request;
    private TextView error, preview;
    private boolean reviewing;
    private int generation;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        prefs = getSharedPreferences("ranking", MODE_PRIVATE);
        program = prefs.getString("program", "");
        if (state != null) {
            query = state.getString("query", "");
            prompt = state.getString("prompt", "");
        }
        loadApps();
        home();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("query", query);
        out.putString("prompt", prompt);
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Map<ComponentName, ResolveInfo> discovered = new LinkedHashMap<>();
        for (String category : new String[]{Intent.CATEGORY_LAUNCHER, Intent.CATEGORY_LEANBACK_LAUNCHER}) {
            Intent filter = new Intent(Intent.ACTION_MAIN).addCategory(category);
            for (ResolveInfo info : pm.queryIntentActivities(filter, 0)) {
                ActivityInfo a = info.activityInfo;
                if (a.exported && !a.packageName.equals(getPackageName())) {
                    discovered.put(new ComponentName(a.packageName, a.name), info);
                }
            }
        }

        Map<ComponentName, String> names = new LinkedHashMap<>();
        Set<String> duplicates = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        Set<String> seen = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Map.Entry<ComponentName, ResolveInfo> item : discovered.entrySet()) {
            String label = item.getValue().loadLabel(pm).toString()
                    .replaceAll("[\\p{C}\\s]+", " ").trim();
            if (label.isEmpty()) label = item.getKey().getPackageName();
            if (!seen.add(label)) duplicates.add(label);
            names.put(item.getKey(), label);
        }
        apps.clear();
        for (Map.Entry<ComponentName, String> item : names.entrySet()) {
            ComponentName component = item.getKey();
            String name = item.getValue();
            if (duplicates.contains(name)) name += " (" + component.getPackageName() + ")";
            String unique = name;
            for (int i = 2; apps.containsKey(unique); i++) unique = name + " " + i;
            apps.put(unique, discovered.get(component));
        }
    }

    private void open(ResolveInfo info) {
        ActivityInfo a = info.activityInfo;
        try {
            startActivity(Intent.makeMainActivity(new ComponentName(a.packageName, a.name)));
        } catch (ActivityNotFoundException | SecurityException ex) {
            Toast.makeText(this, "Couldn't open this app.", Toast.LENGTH_SHORT).show();
            loadApps();
            home();
        }
    }

    private void home() {
        generation++;
        reviewing = false;
        index = new SearchEngine.Index(new ArrayList<>(apps.keySet()), program);
        LinearLayout page = page();
        search = field("Search apps", "Search apps", false);
        search.setText(query);
        add(page, search, 20);
        search.setOnEditorActionListener((v, id, event) -> {
            List<String> matches = index.rank(query);
            if (!matches.isEmpty()) open(apps.get(matches.get(0)));
            return true;
        });

        LinearLayout controls = column();
        add(page, controls, 0);
        if (prefs.contains("previous")) {
            LinearLayout active = row();
            stretch(active, text(prefs.getString("summary", "Custom ranking"), 14, MINT));
            active.addView(action("Undo", false, v -> {
                prefs.edit().putString("program", prefs.getString("previous", ""))
                        .remove("previous").remove("summary").apply();
                program = prefs.getString("program", "");
                home();
                Toast.makeText(this, "Previous ranking restored", Toast.LENGTH_SHORT).show();
            }));
            add(controls, active, 10);
        }

        LinearLayout panel = column();
        panel.setBackground(shape(PANEL, 18, 0));
        panel.setPadding(dp(16), dp(16), dp(16), dp(14));
        add(controls, panel, 16);
        add(panel, label("RANKING AGENT", MINT), 0);
        request = field("Ranking request", "Which app should appear first?", true);
        request.setText(prompt);
        request.setOnEditorActionListener((v, id, event) -> {
            propose();
            return true;
        });
        add(panel, request, 10);
        error = text("", 14, 0xffffb2a3);
        error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        error.setVisibility(View.GONE);
        add(panel, error, 8);
        LinearLayout buttons = row();
        stretch(buttons, action("Try example", false, v -> example()));
        preview = action("Preview", true, v -> propose());
        stretch(buttons, preview);
        add(panel, buttons, 12);
        results = column();
        add(page, results, 24);
        // Leave the space above the keyboard for results while typing a search.
        View.OnFocusChangeListener decorate = search.getOnFocusChangeListener();
        Runnable showResults = () -> {
            boolean ime;
            if (Build.VERSION.SDK_INT >= 30 && page.getRootWindowInsets() != null) {
                ime = page.getRootWindowInsets().isVisible(WindowInsets.Type.ime());
            } else {
                Rect visible = new Rect();
                page.getWindowVisibleDisplayFrame(visible);
                ime = page.getRootView().getHeight() - visible.bottom > dp(112);
            }
            boolean typing = search.hasFocus() && ime;
            controls.setVisibility(typing ? View.GONE : View.VISIBLE);
        };
        ((View) page.getParent()).addOnLayoutChangeListener(
                (view, l, t, r, b, oldL, oldT, oldR, oldB) -> showResults.run());
        search.setOnFocusChangeListener((v, hasFocus) -> {
            decorate.onFocusChange(v, hasFocus);
            showResults.run();
        });
        watch(search, () -> {
            query = search.getText().toString();
            renderResults();
        });
        watch(request, () -> {
            prompt = request.getText().toString();
            generation++;
            preview.setEnabled(true);
            preview.setText("Preview");
            error.setVisibility(View.GONE);
        });
        renderResults();
    }

    private void renderResults() {
        List<String> matches = index.rank(query);
        results.removeAllViews();
        add(results, label((query.isEmpty() ? "ALL APPS" : "RESULTS") + "  /  " + matches.size(), MUTED), 0);
        if (matches.isEmpty()) {
            add(results, text(apps.isEmpty() ? "No launchable apps found." : "No matches. Try a shorter search.", 16, INK), 16);
        }
        appendRows(matches, 0);
    }

    private void appendRows(List<String> matches, int start) {
        int end = Math.min(matches.size(), start + 16);
        for (int i = start; i < end; i++) {
            String name = matches.get(i);
            ResolveInfo info = apps.get(name);
            TextView app = text(name, 17, INK);
            app.setMinHeight(dp(58));
            app.setGravity(Gravity.CENTER_VERTICAL);
            app.setMaxLines(2);
            app.setEllipsize(TextUtils.TruncateAt.END);
            app.setCompoundDrawablePadding(dp(14));
            Drawable icon = info.loadIcon(getPackageManager());
            if (icon != null) {
                icon.setBounds(0, 0, dp(34), dp(34));
                app.setCompoundDrawablesRelative(icon, null, null, null);
            }
            app.setContentDescription("Open " + name);
            app.setOnClickListener(v -> open(info));
            app.setFocusable(true);
            app.setBackgroundResource(android.R.drawable.list_selector_background);
            add(results, app, 4);
        }
        if (end < matches.size()) add(results, action("Show more apps", false, v -> {
            results.removeView(v);
            appendRows(matches, end);
        }), 8);
    }

    private void example() {
        List<String> all = index.rank("");
        if (all.size() < 2) {
            message("Install at least two launchable apps to compare rankings.");
            return;
        }
        // Keep the promoted app visible in both five-row preview columns.
        String target = all.get(1);
        for (int i = 2; i < Math.min(all.size(), 5); i++) {
            if (all.get(i).length() < target.length()) target = all.get(i);
        }
        request.setText("Put " + target + " first");
        request.setSelection(request.length());
    }

    private void message(String reason) {
        error.setText(reason);
        error.setContentDescription("Request error");
        error.setVisibility(View.VISIBLE);
        error.announceForAccessibility(reason);
    }

    private void propose() {
        if (!preview.isEnabled()) return;
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(request.getWindowToken(), 0);
        error.setVisibility(View.GONE);
        if (prompt.trim().isEmpty()) {
            message("Try “Put Camera first” or choose an example from your apps.");
            return;
        }
        preview.setEnabled(false);
        preview.setText("Testing…");
        int ticket = ++generation;
        ProposalClient.propose(this, new ArrayList<>(apps.keySet()), prompt, program, (candidate, problem) -> {
            if (ticket != generation || isDestroyed() || isFinishing()) return;
            preview.setEnabled(true);
            preview.setText("Preview");
            if (candidate == null) message(problem);
            else review(candidate);
        });
    }

    private void review(SearchEngine.Proposal candidate) {
        reviewing = true;
        LinearLayout page = page();
        TextView title = text("Review change", 27, INK);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        add(page, title, 20);
        add(page, text(candidate.summary, 16, MUTED), 8);
        add(page, label(candidate.query.isEmpty() ? "ALL APPS" : "SEARCH   “" + candidate.query + "”", MUTED), 24);
        LinearLayout compare = row();
        compare.setGravity(Gravity.TOP);
        stretch(compare, comparison("Before", index.rank(candidate.query), MUTED));
        compare.addView(new Space(this), dp(8), 1);
        SearchEngine.Index after = new SearchEngine.Index(new ArrayList<>(apps.keySet()), candidate.program);
        stretch(compare, comparison("After", after.rank(candidate.query), MINT));
        add(page, compare, 10);
        add(page, text(candidate.evidence, 15, MINT), 18);
        add(page, text("Only Nodroid search will change. Undo restores the previous ranking.", 14, MUTED), 12);
        LinearLayout buttons = row();
        stretch(buttons, action("Cancel", false, v -> home()));
        stretch(buttons, action("Apply change", true, v -> {
            prefs.edit().putString("previous", program).putString("program", candidate.program)
                    .putString("summary", candidate.summary).apply();
            program = candidate.program;
            query = candidate.query;
            prompt = "";
            home();
        }));
        add(page, buttons, 18);
    }

    private LinearLayout comparison(String title, List<String> names, int color) {
        LinearLayout col = column();
        col.setPadding(dp(12), dp(14), dp(12), dp(14));
        col.setBackground(shape(PANEL, 14, 0));
        add(col, label(title.toUpperCase(Locale.ROOT), color), 0);
        StringBuilder lines = new StringBuilder();
        for (int i = 0; i < Math.min(names.size(), 5); i++) {
            if (i > 0) lines.append('\n');
            lines.append(i + 1).append(". ").append(names.get(i));
        }
        TextView list = text(lines.toString(), 15, INK);
        list.setLineSpacing(dp(6), 1f);
        list.setContentDescription(title);
        add(col, list, 12);
        return col;
    }

    @Override public void onBackPressed() {
        if (reviewing) home();
        else super.onBackPressed();
    }

    private LinearLayout page() {
        FrameLayout viewport = new FrameLayout(this);
        viewport.setBackgroundColor(BG);
        viewport.setFocusableInTouchMode(true);
        if (Build.VERSION.SDK_INT >= 30) {
            viewport.setOnApplyWindowInsetsListener((v, window) -> {
                Insets safe = window.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        ScrollView scroll = new ScrollView(this);
        viewport.addView(scroll);
        LinearLayout page = column();
        page.setPadding(dp(20), dp(22), dp(20), dp(32));
        FrameLayout.LayoutParams layout = new FrameLayout.LayoutParams(
                getResources().getConfiguration().screenWidthDp > 620 ? dp(620) : -1, -2, Gravity.CENTER_HORIZONTAL);
        scroll.addView(page, layout);
        LinearLayout header = row();
        TextView title = text("Nodroid", 24, INK);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        Drawable icon = getApplicationInfo().loadIcon(getPackageManager());
        icon.setBounds(0, 0, dp(34), dp(34));
        title.setCompoundDrawablesRelative(icon, null, null, null);
        title.setCompoundDrawablePadding(dp(9));
        title.setGravity(Gravity.CENTER_VERTICAL);
        stretch(header, title);
        header.addView(label("●  ON DEVICE", MINT));
        add(page, header, 0);
        setContentView(viewport);
        viewport.requestFocus();
        viewport.requestApplyInsets();
        return page;
    }

    private void watch(EditText field, Runnable update) {
        field.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            public void afterTextChanged(Editable s) { update.run(); }
        });
    }

    private EditText field(String description, String hint, boolean multiline) {
        EditText field = new EditText(this);
        field.setContentDescription(description);
        field.setHint(hint);
        field.setHintTextColor(MUTED);
        field.setTextColor(INK);
        field.setTextSize(multiline ? 16 : 18);
        field.setSingleLine(!multiline);
        field.setMaxLines(multiline ? 3 : 1);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS |
                (multiline ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0));
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(256)});
        field.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING |
                (multiline ? EditorInfo.IME_ACTION_DONE : EditorInfo.IME_ACTION_SEARCH));
        field.setPadding(dp(14), dp(13), dp(14), dp(13));
        field.setMinHeight(dp(54));
        field.setBackground(shape(multiline ? BG : PANEL, 12, LINE));
        field.setOnFocusChangeListener((v, focused) ->
                v.setBackground(shape(multiline ? BG : PANEL, 12, focused ? MINT : LINE)));
        return field;
    }

    private TextView action(String name, boolean primary, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(name);
        button.setAllCaps(false);
        button.setTextSize(15);
        button.setContentDescription(name);
        button.setMinHeight(dp(48));
        button.setElevation(0);
        button.setStateListAnimator(null);
        button.setTextColor(primary ? BG : MINT);
        button.setPadding(dp(8), dp(8), dp(8), dp(8));
        button.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x5590a9be),
                shape(primary ? MINT : Color.TRANSPARENT, 12, 0), shape(Color.WHITE, 12, 0)));
        button.setOnClickListener(listener);
        return button;
    }

    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(radius));
        shape.setColor(color);
        if (stroke != 0) shape.setStroke(dp(1), stroke);
        return shape;
    }

    private TextView label(String value, int color) {
        TextView label = text(value, 12, color);
        label.setTypeface(Typeface.MONOSPACE);
        label.setLetterSpacing(0.09f);
        return label;
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout row() {
        LinearLayout layout = new LinearLayout(this);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    private void add(LinearLayout parent, View view, int gap) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(gap);
        parent.addView(view, params);
    }

    private void stretch(LinearLayout row, View view) {
        row.addView(view, new LinearLayout.LayoutParams(0, -2, 1));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
