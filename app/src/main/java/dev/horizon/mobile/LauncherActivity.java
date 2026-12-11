package dev.horizon.mobile;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.Settings;
import android.text.InputType;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import android.widget.Switch;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

public class LauncherActivity extends Activity {
    private static final int PICK_ZIP = 1, PICK_LAYOUT = 2, REQ_STORAGE_SETTINGS = 3, REQ_STORAGE_LEGACY = 4;
    private SharedPreferences prefs;
    private TextView status, importState, distLabel, accountLabel, layoutLabel;
    private EditText world, nick;
    private SeekBar dist;
    private Switch startInWorld, creativeSwitch;
    private float dp;
    private boolean pendingQuickInstall;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            build();
        } catch (Throwable e) {
            saveCrash(e);
            java.io.StringWriter sw = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(sw));
            TextView t = new TextView(this);
            t.setText("Меню не смогло открыться:\n\n" + sw);
            t.setTextColor(Color.WHITE);
            t.setBackgroundColor(0xFF101418);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            t.setTextIsSelectable(true);
            t.setPadding(40, 80, 40, 40);
            ScrollView sv = new ScrollView(this);
            sv.addView(t);
            setContentView(sv);
        }
    }

    /** Writes a menu-process Java failure where "Логи и ошибки" reads it. */
    private void saveCrash(Throwable e) {
        try {
            File f = Dirs.javaCrash(this);
            f.getParentFile().mkdirs();
            java.io.StringWriter sw = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(sw));
            try (FileWriter w = new FileWriter(f)) {
                w.write(new java.util.Date() + "\nprocess menu\nthread " + Thread.currentThread().getName() + "\n" + sw);
            }
        } catch (Throwable ignored) {}
    }

    private Md3 m;
    private TextView play, playHint, scaleLabel, opacityLabel;
    private LinearLayout worldGroup, chipRow;
    private SeekBar scaleSeek, opacitySeek;

    private void build() {
        prefs = getSharedPreferences("launcher", MODE_PRIVATE);
        dp = getResources().getDisplayMetrics().density;
        m = new Md3(this);
        Dirs.home(this); // makes Android/data/<package>/files exist

        final ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(m.surface);
        scroll.setVerticalScrollBarEnabled(false);
        final LinearLayout root = m.column();
        root.setPadding(px(16), px(16), px(16), px(28));
        scroll.addView(root);
        // edge to edge: the bars take the page's colour and the content keeps clear of them
        getWindow().setStatusBarColor(m.surface);
        getWindow().setNavigationBarColor(m.surface);
        if (!m.dark) {
            scroll.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }

        int n = 0;

        // ---- hero: name, state of the game files, the one big button
        LinearLayout hero = m.column();
        android.graphics.drawable.GradientDrawable heroBg = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR, new int[]{m.primaryContainer, m.container});
        heroBg.setCornerRadius(40 * dp);
        hero.setBackground(heroBg);
        hero.setPadding(px(24), px(28), px(24), px(24));
        TextView kicker = m.text("MINECRAFT JAVA 26.3  ·  RUST", Md3.LABEL, Md3.alpha(m.onPrimaryContainer, 0.75f));
        hero.addView(kicker);
        TextView title = m.text("Horizon", Md3.DISPLAY, m.onPrimaryContainer);
        title.setPadding(0, px(4), 0, px(14));
        hero.addView(title);
        status = m.text("", Md3.BODY, m.onPrimaryContainer);
        hero.addView(status);
        play = m.hero("▶   Играть", v -> play());
        hero.addView(play, m.buttonParams(20, 72));
        playHint = m.text("", Md3.BODY, Md3.alpha(m.onPrimaryContainer, 0.8f));
        playHint.setGravity(android.view.Gravity.CENTER);
        playHint.setPadding(0, px(10), 0, 0);
        hero.addView(playHint);
        root.addView(hero);
        m.enter(hero, n++);

        // ---- the game
        LinearLayout game = m.card("Игра", "⛏");
        game.addView(m.text("Дальность прорисовки", Md3.BODY, m.onVariant), m.lp(-2, -2, 14));
        distLabel = m.text("", Md3.TITLE, m.onSurface);
        game.addView(distLabel);
        dist = m.slider(22, prefs.getInt("distance", 8) - 2, new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) { distLabel.setText((p + 2) + " чанков"); }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) { saveSettings(); }
        });
        distLabel.setText((dist.getProgress() + 2) + " чанков");
        game.addView(dist);

        startInWorld = m.toggle(Settings.startInWorld(this), on -> {
            prefs.edit().putBoolean("start_in_world", on).commit();
            refreshPlay();
        });
        LinearLayout swRow = m.row();
        swRow.setPadding(0, px(10), 0, px(2));
        LinearLayout swTexts = m.column();
        swTexts.addView(m.text("Сразу в мир", Md3.TITLE, m.onSurface));
        TextView swSub = m.text("Пропустить главное меню Horizon и открыть мир ниже", Md3.BODY, m.onVariant);
        swSub.setPadding(0, px(2), px(12), 0);
        swTexts.addView(swSub);
        swRow.addView(swTexts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        swRow.addView(startInWorld);
        game.addView(swRow);

        worldGroup = m.column();
        worldGroup.addView(m.text("Название мира", Md3.BODY, m.onVariant), m.lp(-2, -2, 12));
        world = m.field(prefs.getString("world", "New World"), InputType.TYPE_CLASS_TEXT);
        world.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable e) { if (playHint != null) refreshPlay(); }
        });
        worldGroup.addView(world, m.lp(ViewGroup.LayoutParams.MATCH_PARENT, -2, 6));
        creativeSwitch = m.toggle(prefs.getBoolean("creative", false), on -> prefs.edit().putBoolean("creative", on).commit());
        LinearLayout crRow = m.row();
        crRow.setPadding(0, px(10), 0, 0);
        LinearLayout crTexts = m.column();
        crTexts.addView(m.text("Творческий режим", Md3.TITLE, m.onSurface));
        crTexts.addView(m.text("Для нового мира", Md3.BODY, m.onVariant));
        crRow.addView(crTexts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        crRow.addView(creativeSwitch);
        worldGroup.addView(crRow);
        game.addView(worldGroup);
        root.addView(game, m.lp(ViewGroup.LayoutParams.MATCH_PARENT, -2, 14));
        m.enter(game, n++);

        // ---- controls
        LinearLayout controls = m.card("Управление", "🎮");
        layoutLabel = m.text("", Md3.TITLE, m.onSurface);
        layoutLabel.setPadding(0, px(14), 0, 0);
        controls.addView(layoutLabel);
        LinearLayout layoutButtons = m.row();
        TextView choose = m.tonal("Выбрать", v -> chooseLayout());
        TextView editor = m.tonal("Редактор", v -> startActivity(new Intent(this, LayoutEditorActivity.class)));
        layoutButtons.addView(choose, new LinearLayout.LayoutParams(0, px(48), 1));
        View gap = new View(this);
        layoutButtons.addView(gap, new LinearLayout.LayoutParams(px(10), 1));
        layoutButtons.addView(editor, new LinearLayout.LayoutParams(0, px(48), 1));
        controls.addView(layoutButtons, m.lp(ViewGroup.LayoutParams.MATCH_PARENT, px(48), 12));
        controls.addView(m.plain("Импорт раскладки Mojo (.json / .zip)", v -> pickLayout()), m.buttonParams(4, 44));
        refreshLayout();

        controls.addView(m.text("Размер раскладки", Md3.BODY, m.onVariant), m.lp(-2, -2, 16));
        scaleLabel = m.text("", Md3.TITLE, m.onSurface);
        controls.addView(scaleLabel);
        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipRow = m.row();
        chipScroll.addView(chipRow);
        controls.addView(chipScroll, m.lp(ViewGroup.LayoutParams.MATCH_PARENT, -2, 8));
        scaleSeek = m.slider(30, (Math.min(Settings.layoutScale(this), 200) - 50) / 5, new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (u) setScale(50 + p * 5);
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        controls.addView(scaleSeek);
        refreshScale();

        controls.addView(m.text("Прозрачность кнопок", Md3.BODY, m.onVariant), m.lp(-2, -2, 16));
        opacityLabel = m.text("", Md3.TITLE, m.onSurface);
        controls.addView(opacityLabel);
        opacitySeek = m.slider(100, Settings.buttonOpacity(this), new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (u) setOpacity(p);
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        controls.addView(opacitySeek);
        refreshOpacity();
        controls.addView(m.switchRow("Заглавные буквы", "Подписи кнопок капсом, как в MojoLauncher по умолчанию",
                Settings.buttonAllCaps(this), on -> prefs.edit().putBoolean("button_all_caps", on).commit(), null));

        controls.addView(m.switchRow("Жесты касания", "Тап по экрану бьёт и ставит, удержание ломает. Выключено: это делают кнопки раскладки и мышь",
                Settings.touchGestures(this), on -> prefs.edit().putBoolean("touch_gestures", on).commit(), null));
        controls.addView(m.switchRow("Виртуальная мышь", "Палец двигает курсор как тачпад, тап щёлкает. Включается и кнопкой раскладки",
                Settings.virtualMouse(this), on -> prefs.edit().putBoolean("virtual_mouse", on).commit(), null));
        root.addView(controls, m.lp(ViewGroup.LayoutParams.MATCH_PARENT, -2, 14));
        m.enter(controls, n++);

        // ---- screen
        LinearLayout screen = m.card("Экран", "📈");
        screen.addView(m.switchRow("Счётчик FPS", "Счётчик самой игры, в углу экрана. Тоже включается в игре: Options → Horizon Settings → Extras",
                Settings.showFps(this), on -> { prefs.edit().putBoolean("show_fps", on).commit(); ExtrasFile.setFps(this, on); }, null));
        root.addView(screen, m.lp(ViewGroup.LayoutParams.MATCH_PARENT, -2, 14));
        m.enter(screen, n++);

        // ---- account
        LinearLayout account = m.card("Аккаунт", "👤");
        accountLabel = m.text("", Md3.BODY, m.onVariant);
        accountLabel.setPadding(0, px(12), 0, 0);
        account.addView(accountLabel);
        LinearLayout accountButtons = m.row();
        accountButtons.addView(m.filled("Войти через Ely.by", v -> elyDialog()), new LinearLayout.LayoutParams(0, px(52), 1));
        View gap2 = new View(this);
        accountButtons.addView(gap2, new LinearLayout.LayoutParams(px(10), 1));
        accountButtons.addView(m.outlinedButton("Выйти", v -> { Ely.signOut(prefs); refreshAccount(); }), new LinearLayout.LayoutParams(px(120), px(52)));
        account.addView(accountButtons, m.lp(ViewGroup.LayoutParams.MATCH_PARENT, px(52), 14));
        account.addView(m.text("Ник без аккаунта (офлайн)", Md3.BODY, m.onVariant), m.lp(-2, -2, 16));
        nick = m.field(prefs.getString("nick", ""), InputType.TYPE_CLASS_TEXT);
        account.addView(nick, m.lp(ViewGroup.LayoutParams.MATCH_PARENT, -2, 6));
        root.addView(account, m.lp(ViewGroup.LayoutParams.MATCH_PARENT, -2, 14));
        m.enter(account, n++);

        // ---- game files
        LinearLayout files = m.card("Файлы игры", "📦");
        TextView help = m.text("Кнопка «Скачать и установить» заберёт готовый архив " + Dirs.VERSION
                + " из интернета и распакует его. Если архив уже лежит в «Загрузках» — «Установить из Загрузок». "
                + "С ПК папку " + Dirs.VERSION + " из game-files/horizon-client запакуй в zip и выбери вручную.",
                Md3.BODY, m.onVariant);
        help.setPadding(0, px(12), 0, 0);
        files.addView(help);
        files.addView(m.filled("Скачать и установить", v -> downloadAndInstall()), m.buttonParams(14, 48));
        files.addView(m.outlinedButton("Установить из Загрузок", v -> quickInstall()), m.buttonParams(10, 48));
        files.addView(m.outlinedButton("Выбрать zip вручную", v -> pickZip()), m.buttonParams(10, 48));
        importState = m.text("", Md3.BODY, m.onVariant);
        importState.setPadding(0, px(8), 0, 0);
        files.addView(importState);
        root.addView(files, m.lp(ViewGroup.LayoutParams.MATCH_PARENT, -2, 14));
        m.enter(files, n++);

        root.addView(m.outlinedButton("Логи и ошибки", v -> startActivity(new Intent(this, LogActivity.class))), m.buttonParams(14, 48));

        scroll.setOnApplyWindowInsetsListener((v, in) -> {
            root.setPadding(px(16) + in.getSystemWindowInsetLeft(), px(16) + in.getSystemWindowInsetTop(),
                    px(16) + in.getSystemWindowInsetRight(), px(28) + in.getSystemWindowInsetBottom());
            return in;
        });
        setContentView(scroll);
        refreshPlay();
    }

    private TextView scaleChip(int value) {
        final int v = value;
        return m.chip(value + "%", Settings.layoutScale(this) == value, x -> setScale(v));
    }

    private void setScale(int percent) {
        prefs.edit().putInt("layout_scale", percent).commit();
        scaleSeek.setProgress((Math.min(percent, 200) - 50) / 5);
        refreshScale();
    }

    private void refreshScale() {
        int now = Settings.layoutScale(this);
        scaleLabel.setText(now + " %");
        chipRow.removeAllViews();
        for (int v : new int[]{50, 75, 90, 100, 110, 120, 130, 150, 175, 200}) {
            TextView c = scaleChip(v);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, px(40));
            p.rightMargin = px(8);
            chipRow.addView(c, p);
        }
    }

    private void setOpacity(int percent) {
        prefs.edit().putInt("button_transparency", percent).commit();
        opacitySeek.setProgress(percent);
        refreshOpacity();
    }

    private void refreshOpacity() {
        opacityLabel.setText(Settings.buttonOpacity(this) + " %");
    }

    /** The big button says where it goes: the main menu, or straight into the world. */
    private void refreshPlay() {
        boolean direct = startInWorld.isChecked();
        worldGroup.setVisibility(direct ? View.VISIBLE : View.GONE);
        playHint.setText(direct ? "Откроется мир «" + world.getText().toString().trim() + "»" : "Откроется главное меню Horizon");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (pendingQuickInstall && storageReady()) {
            pendingQuickInstall = false;
            quickInstall();
        }
        if (status != null) refreshStatus();
        if (layoutLabel != null) refreshLayout();   // the editor may have changed the chosen layout
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveSettings();
    }

    private void refreshStatus() {
        boolean ok = Dirs.hasResources(this);
        StringBuilder s = new StringBuilder();
        s.append(ok ? "✔  Файлы игры на месте" : "✖  Файлов игры нет: нажми «Скачать и установить»");
        if (crashedSinceLastLaunch()) s.append("\n⚠  Прошлый запуск завершился ошибкой: смотри «Логи и ошибки»");
        status.setText(s);
        status.setTextColor(ok ? m.onPrimaryContainer : m.onErrorContainer);
        status.setBackground(m.shape(ok ? Md3.alpha(m.primary, 0.22f) : m.errorContainer, 18));
        status.setPadding(px(14), px(10), px(14), px(10));
        refreshAccount();
    }

    private void refreshAccount() {
        String n = Ely.name(prefs);
        accountLabel.setText(n == null
                ? "Не вошли: офлайн (одиночная игра, LAN, офлайн-серверы)"
                : "Ely.by: " + n + "\nОнлайн-игра только на серверах с авторизацией Ely.by");
    }

    private void elyDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(px(20), px(8), px(20), 0);
        EditText user = new EditText(this); user.setHint("Ник или email Ely.by"); user.setSingleLine(true);
        EditText pass = new EditText(this); pass.setHint("Пароль"); pass.setSingleLine(true);
        pass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText code = new EditText(this); code.setHint("Код 2FA (если включён)"); code.setSingleLine(true);
        box.addView(user); box.addView(pass); box.addView(code);
        m.show(new android.app.AlertDialog.Builder(this).setTitle("Вход через Ely.by").setView(box)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Войти", (d, w) -> {
                    String u = user.getText().toString().trim(), pw = pass.getText().toString(), cd = code.getText().toString().trim();
                    new Thread(() -> {
                        String msg;
                        try { Ely.signIn(prefs, u, pw, cd); msg = "Вошли как " + Ely.name(prefs); }
                        catch (Throwable e) { msg = "Не вошли: " + e.getMessage(); }
                        final String m = msg;
                        runOnUiThread(() -> { Toast.makeText(this, m, Toast.LENGTH_LONG).show(); refreshAccount(); });
                    }, "ely").start();
                }));
    }

    private boolean crashedSinceLastLaunch() {
        long since = prefs.getLong("last_launch", 0);
        if (since == 0) return false;
        if (Dirs.javaCrash(this).lastModified() > since) return true;
        File[] reports = Dirs.crashes(this).listFiles();
        if (reports != null) for (File f : reports) if (f.lastModified() > since) return true;
        return false;
    }

    private void saveSettings() {
        if (dist == null) return;
        prefs.edit().putInt("distance", dist.getProgress() + 2)
                .putString("world", world.getText().toString().trim())
                .putString("nick", nick.getText().toString().trim())
                .putBoolean("creative", creativeSwitch.isChecked()).commit();
    }

    private void play() {
        if (!Dirs.hasResources(this)) {
            m.show(new android.app.AlertDialog.Builder(this)
                    .setTitle("Файлы игры не установлены")
                    .setMessage("Лаунчер скачает готовый архив " + Dirs.VERSION + " из интернета и распакует его. "
                            + "Если архив уже есть в «Загрузках», можно взять его оттуда.")
                    .setPositiveButton("Скачать", (d, w) -> downloadAndInstall())
                    .setNeutralButton("Из Загрузок", (d, w) -> quickInstall())
                    .setNegativeButton("Отмена", null));
            return;
        }
        saveSettings();
        final boolean direct = startInWorld.isChecked();
        final boolean gestures = Settings.touchGestures(this);
        final List<String> a = new ArrayList<>();
        a.add("--resources"); a.add(Dirs.resources(this).getAbsolutePath());
        a.add("--render-distance"); a.add(String.valueOf(dist.getProgress() + 2));
        // No --world: the game opens Horizon's own main menu (worlds, servers, options).
        String w = world.getText().toString().trim();
        if (direct && !w.isEmpty()) {
            a.add("--world"); a.add(w);
            if (creativeSwitch.isChecked()) a.add("--creative");
        }
        final String offlineNick = nick.getText().toString().trim();

        new Thread(() -> {
            File home = Dirs.home(this);
            File env = new File(home, "game-env.txt"), session = new File(home, "session.json");
            env.delete();
            session.delete();
            ExtrasFile.setFps(this, Settings.showFps(this));
            final StringBuilder envText = new StringBuilder();
            if (gestures) envText.append("HORIZON_TOUCH_GESTURES=1\n");
            String warning = null;
            boolean signed = false;
            if (Ely.signedIn(prefs)) {
                try {
                    Ely.refresh(prefs);
                    Ely.writeSession(prefs, session);          // the game reads it within two minutes, then deletes it
                    a.add("--session-file"); a.add(session.getAbsolutePath());
                    envText.append("HORIZON_JOIN_URL=").append(Ely.JOIN_URL).append('\n');
                    signed = true;
                } catch (Throwable e) {
                    warning = "Ely.by: " + e.getMessage() + ". Играю офлайн, войди заново.";
                }
            }
            if (!signed && !offlineNick.isEmpty()) { a.add("--name"); a.add(offlineNick); }
            try {
                if (envText.length() > 0) try (FileWriter f = new FileWriter(env)) { f.write(envText.toString()); }
                try (FileWriter f = new FileWriter(new File(home, "game-args.txt"))) {
                    f.write(String.join("\n", a));
                }
            } catch (Throwable e) {
                final String msg = "Не записал аргументы: " + e;
                runOnUiThread(() -> Toast.makeText(this, msg, Toast.LENGTH_LONG).show());
                return;
            }
            final String warn = warning;
            runOnUiThread(() -> {
                if (warn != null) Toast.makeText(this, warn, Toast.LENGTH_LONG).show();
                prefs.edit().putLong("last_launch", System.currentTimeMillis()).commit();
                startActivity(new Intent(this, HorizonActivity.class));
            });
        }, "play").start();
    }

    private void refreshLayout() {
        layoutLabel.setText(LayoutStore.title(LayoutStore.active(this)));
    }

    private void chooseLayout() {
        final List<String> ids = LayoutStore.list(this);
        String[] names = new String[ids.size()];
        for (int i = 0; i < names.length; i++) names[i] = LayoutStore.title(ids.get(i));
        m.show(new android.app.AlertDialog.Builder(this).setTitle("Раскладка управления")
                .setItems(names, (d, which) -> {
                    String id = ids.get(which);
                    if (!LayoutStore.SIMPLE.equals(id)) {
                        try { LayoutStore.load(this, id); }
                        catch (Throwable e) { Toast.makeText(this, "Не подходит: " + e.getMessage(), Toast.LENGTH_LONG).show(); return; }
                    }
                    LayoutStore.setActive(this, id);
                    refreshLayout();
                }));
    }

    private void pickLayout() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, PICK_LAYOUT);
    }

    private void pickZip() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/zip", "application/x-zip-compressed", "application/octet-stream"});
        // Start in Downloads: that is where tools/termux_prepare.sh writes the zip.
        i.putExtra("android.provider.extra.INITIAL_URI",
                DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Download"));
        startActivityForResult(i, PICK_ZIP);
    }

    private interface Progress { void on(long done, long total); }

    /** One tap: download the prepared zip from the public release, verify it and unpack it. */
    private void downloadAndInstall() {
        final File zip = new File(Dirs.home(this), "horizon-" + Dirs.VERSION + "-files.zip");
        importState.setText("Скачивание…");
        new Thread(() -> {
            try {
                download(Dirs.gameFilesUrl(), zip, (done, total) -> {
                    String text = total > 0
                            ? "Скачано " + (done >> 20) + " из " + (total >> 20) + " МБ…"
                            : "Скачано " + (done >> 20) + " МБ…";
                    runOnUiThread(() -> importState.setText(text));
                });
                if (!sha256(zip).equals(Dirs.GAME_FILES_SHA256)) {
                    //noinspection ResultOfMethodCallIgnored
                    zip.delete();
                    throw new IOException("скачанный файл повреждён (не совпал SHA-256)");
                }
                runOnUiThread(() -> startImport(Uri.fromFile(zip), zip.getName()));
            } catch (Throwable e) {
                runOnUiThread(() -> importState.setText("Ошибка скачивания: " + e.getMessage()));
            }
        }, "download").start();
    }

    private static void download(String url, File out, Progress progress) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20_000);
        c.setReadTimeout(60_000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "horizon-android");
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code);
            long total = c.getContentLengthLong();
            File tmp = new File(out.getPath() + ".part");
            long done = 0, shown = 0;
            try (InputStream in = new BufferedInputStream(c.getInputStream());
                 OutputStream os = new BufferedOutputStream(new FileOutputStream(tmp))) {
                byte[] buf = new byte[1 << 16];
                for (int r; (r = in.read(buf)) > 0; ) {
                    os.write(buf, 0, r);
                    done += r;
                    if (done - shown >= (1 << 20)) {
                        shown = done;
                        progress.on(done, total);
                    }
                }
            }
            if (!tmp.renameTo(out)) throw new IOException("не удалось сохранить " + out.getName());
        } finally {
            c.disconnect();
        }
    }

    private static String sha256(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new BufferedInputStream(new FileInputStream(f))) {
            byte[] buf = new byte[1 << 16];
            for (int r; (r = in.read(buf)) > 0; ) md.update(buf, 0, r);
        }
        StringBuilder s = new StringBuilder();
        for (byte b : md.digest()) s.append(String.format("%02x", b));
        return s.toString();
    }

    /** One tap: take the newest horizon-*.zip from Downloads and unpack it in place. */
    private void quickInstall() {
        if (!storageReady()) {
            pendingQuickInstall = true;
            requestStorage();
            return;
        }
        File zip = findGameZip();
        if (zip == null) {
            Toast.makeText(this, "В «Загрузках» нет horizon-*.zip — выбери архив вручную", Toast.LENGTH_LONG).show();
            pickZip();
            return;
        }
        startImport(Uri.fromFile(zip), zip.getName());
    }

    /** All-files access on Android 11+, the old read permission before that. */
    private boolean storageReady() {
        if (Build.VERSION.SDK_INT >= 30) return Environment.isExternalStorageManager();
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestStorage() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                startActivityForResult(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName())), REQ_STORAGE_SETTINGS);
            } catch (Throwable e) {
                try {
                    startActivityForResult(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
                            REQ_STORAGE_SETTINGS);
                } catch (Throwable e2) {
                    pendingQuickInstall = false;
                    pickZip();
                }
            }
        } else {
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, REQ_STORAGE_LEGACY);
        }
    }

    /** The launcher's own zip, as written by tools/termux_prepare.sh. */
    private File findGameZip() {
        File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        File[] list = dir.listFiles();
        File best = null;
        if (list != null) for (File f : list) {
            if (!f.isFile()) continue;
            String n = f.getName().toLowerCase(java.util.Locale.ROOT);
            if (!n.endsWith(".zip") || !n.contains("horizon")) continue;
            if (best == null || f.lastModified() > best.lastModified()) best = f;
        }
        return best;
    }

    private void startImport(Uri uri, String name) {
        importState.setText("Установка: " + name);
        new Thread(() -> {
            try {
                ZipImport.run(getContentResolver(), uri, Dirs.resources(this),
                        t -> runOnUiThread(() -> importState.setText(t)));
                runOnUiThread(() -> Toast.makeText(this, "Файлы игры установлены", Toast.LENGTH_LONG).show());
            } catch (Throwable e) {
                runOnUiThread(() -> importState.setText("Ошибка импорта: " + e.getMessage()));
            }
            runOnUiThread(this::refreshStatus);
        }, "import").start();
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        if (req != REQ_STORAGE_LEGACY) return;
        if (storageReady()) {
            pendingQuickInstall = false;
            quickInstall();
        } else {
            pendingQuickInstall = false;
            Toast.makeText(this, "Без доступа к «Загрузкам» выбери zip вручную", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_STORAGE_SETTINGS) {
            if (pendingQuickInstall && storageReady()) {
                pendingQuickInstall = false;
                quickInstall();
            } else {
                pendingQuickInstall = false;
            }
            return;
        }
        if ((req != PICK_ZIP && req != PICK_LAYOUT) || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (req == PICK_LAYOUT) {
            try {
                String id = LayoutStore.importFrom(this, uri);
                LayoutStore.setActive(this, id);
                refreshLayout();
                Toast.makeText(this, "Раскладка «" + LayoutStore.title(id) + "» добавлена и выбрана", Toast.LENGTH_LONG).show();
            } catch (Throwable e) {
                Toast.makeText(this, "Не импортировалась: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
            return;
        }
        startImport(uri, "архив");
    }

    // ---- small UI helper ----
    private int px(int v) { return Math.round(v * dp); }
}
