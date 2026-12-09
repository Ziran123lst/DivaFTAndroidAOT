package com.divaft.launcher;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public class MainActivity extends Activity {
    // Miku Cyber-Dark Palette
    private static final int COL_BG = 0xFF0A0F1C;
    private static final int COL_CARD = 0xFF131C31;
    private static final int COL_CARD_INNER = 0xFF0D1425;
    private static final int COL_BORDER = 0xFF223254;
    private static final int COL_MIKU = 0xFF39C5BB;
    private static final int COL_MIKU_DARK = 0xFF1E8E99;
    private static final int COL_PINK = 0xFFE84393;
    private static final int COL_GREEN = 0xFF10B981;
    private static final int COL_AMBER = 0xFFF59E0B;
    private static final int COL_TEXT = 0xFFF1F5F9;
    private static final int COL_SUB = 0xFF94A3B8;
    private static final int COL_MUTED = 0xFF64748B;

    private static final int REQ_GAME = 41;
    private static final int REQ_DATA = 42;
    private static final int REQ_AOT = 43;
    private static final int REQ_SHADER = 44;
    private static final int REQ_SHOTS = 45;

    private static final String BUNDLED_TITLE_ID = "CUSA08053";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;

    private String gamePath;
    private File dataDir;
    private String customAotDir;
    private String customShaderDir;
    private String screenshotDir;
    private int resPreset = 0; // 0=720p, 1=900p, 2=1080p

    private volatile Process proc;
    private boolean starting;
    private boolean logExpanded = false;

    // UI references
    private TextView pillPerm, pillRegion, pillShader;
    private TextView tvGamePath, tvDataPath, tvAotPath, tvShaderPath, tvShotPath;
    private TextView tvStatus, tvLog, tvLogToggle;
    private ScrollView logScroll;
    private LinearLayout logContainer;
    private Button btnStart, btnStop, btnPerm;
    private Button[] resButtons = new Button[3];
    private CheckBox cbTurnip, cbDrawPipe, cbGsr2, cbFrameStats;

    static File padFile(Context context) {
        return new File(context.getFilesDir(), "pad.state");
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private GradientDrawable roundRect(int fill, int stroke, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(dp(radiusDp));
        if (stroke != 0) gd.setStroke(dp(1), stroke);
        return gd;
    }

    private GradientDrawable gradRect(int startCol, int endCol, int stroke, int radiusDp) {
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT, new int[]{startCol, endCol});
        gd.setCornerRadius(dp(radiusDp));
        if (stroke != 0) gd.setStroke(dp(1), stroke);
        return gd;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (Build.VERSION.SDK_INT >= 21) {
            Window w = getWindow();
            w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            w.setStatusBarColor(COL_BG);
            w.setNavigationBarColor(COL_BG);
        }

        prefs = getPreferences(MODE_PRIVATE);
        dataDir = new File(Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_DOWNLOADS), "diva-data");
        gamePath = prefs.getString("game", null);
        String savedData = prefs.getString("data", null);
        if (savedData != null && !savedData.isEmpty()) dataDir = new File(savedData);
        customAotDir = prefs.getString("aot_dir", null);
        customShaderDir = prefs.getString("shader_dir", null);
        screenshotDir = prefs.getString("shot_dir",
                new File(Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_PICTURES), "DIVA").getPath());
        resPreset = prefs.getInt("res_preset", 0);

        setContentView(buildUi());
        refreshUiState();

        append("DIVA Future Tone DX · Android ARM64 AOT v21.0\n"
                + "全程 100% 原生 ARM64 执行 · 100% 原生 2048×2048 阴影\n"
                + "内置预热着色器缓存（468 文件 + driver.vkcache）将在首次启动自动释放。\n");

        if (Build.VERSION.SDK_INT >= 23) {
            requestPermissions(new String[]{
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
                    android.Manifest.permission.READ_EXTERNAL_STORAGE}, 7);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshUiState();
    }

    private View buildUi() {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(COL_BG);

        ScrollView mainScroll = new ScrollView(this);
        mainScroll.setFillViewport(true);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(14), dp(16), dp(18));

        // 1. Hero Header Card
        content.addView(buildHeroCard());
        addSpacer(content, 12);

        // 2. Game & Multi-Region AOT Card
        content.addView(buildGameCard());
        addSpacer(content, 12);

        // 3. Performance & Graphics Card
        content.addView(buildPerfCard());
        addSpacer(content, 12);

        // 4. Shader Cache & Custom Loading Screen Card
        content.addView(buildCacheCard());
        addSpacer(content, 12);

        // 5. Collapsible Runtime Log Card
        content.addView(buildLogCard());

        mainScroll.addView(content);
        outer.addView(mainScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Sticky Bottom Launch Bar
        outer.addView(buildBottomBar());
        return outer;
    }

    private View buildHeroCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(14));
        card.setBackground(gradRect(0xFF0E2936, COL_CARD, 0xFF28586B, 16));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        View accent = new View(this);
        accent.setBackground(roundRect(COL_MIKU, 0, 3));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(4), dp(36));
        alp.rightMargin = dp(12);
        titleRow.addView(accent, alp);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText("Project DIVA Future Tone DX");
        title.setTextColor(COL_TEXT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        titleCol.addView(title);

        TextView sub = new TextView(this);
        sub.setText("ARM64 原生 AOT 移植 · v21.0 · 零翻译 / 原生阴影");
        sub.setTextColor(COL_MIKU);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        titleCol.addView(sub);

        titleRow.addView(titleCol, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(titleRow);

        addSpacer(card, 12);

        HorizontalScrollView pillScroll = new HorizontalScrollView(this);
        pillScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout pills = new LinearLayout(this);
        pills.setOrientation(LinearLayout.HORIZONTAL);
        pillPerm = makePill("存储权限");
        pillRegion = makePill("未选游戏");
        pillShader = makePill("着色器缓存");
        pills.addView(pillPerm);
        pills.addView(pillRegion);
        pills.addView(pillShader);
        pillScroll.addView(pills);
        card.addView(pillScroll);

        return card;
    }

    private TextView makePill(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(COL_TEXT);
        tv.setPadding(dp(10), dp(5), dp(10), dp(5));
        tv.setBackground(roundRect(COL_CARD_INNER, COL_BORDER, 20));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(8);
        tv.setLayoutParams(lp);
        return tv;
    }

    private void setPill(TextView tv, String text, int color) {
        tv.setText(text);
        tv.setTextColor(color);
        int bg = (color & 0x00FFFFFF) | 0x22000000;
        tv.setBackground(roundRect(bg, color, 20));
    }

    private LinearLayout makeCard(String heading, String subtitle) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        card.setBackground(roundRect(COL_CARD, COL_BORDER, 14));

        TextView h = new TextView(this);
        h.setText(heading);
        h.setTextColor(COL_TEXT);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(h);

        if (subtitle != null) {
            TextView s = new TextView(this);
            s.setText(subtitle);
            s.setTextColor(COL_SUB);
            s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            s.setPadding(0, dp(2), 0, dp(8));
            card.addView(s);
        } else {
            addSpacer(card, 8);
        }
        return card;
    }

    private View buildGameCard() {
        LinearLayout card = makeCard("游戏与多地区 AOT",
                "内置 CUSA08053 (日/港中 DX) AOT；其他地区可外置自定义 AOT 文件夹");

        tvGamePath = addPathRow(card, "游戏目录", "选择", v -> pick(REQ_GAME));
        tvDataPath = addPathRow(card, "数据目录", "更改", v -> pick(REQ_DATA));
        tvAotPath = addPathRow(card, "外置地区 AOT（可选）", "选择", v -> pick(REQ_AOT));

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setPadding(0, dp(6), 0, 0);

        btnPerm = makeActionBtn("授权全部文件权限", COL_AMBER, false);
        btnPerm.setOnClickListener(v -> requestStorage());
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(
                0, dp(38), 1f);
        lp1.rightMargin = dp(8);
        btnRow.addView(btnPerm, lp1);

        Button btnResetAot = makeActionBtn("恢复内置 CUSA08053 AOT", COL_SUB, false);
        btnResetAot.setOnClickListener(v -> {
            customAotDir = null;
            prefs.edit().remove("aot_dir").apply();
            refreshUiState();
            toast("已切换回内置 CUSA08053 AOT");
        });
        btnRow.addView(btnResetAot, new LinearLayout.LayoutParams(0, dp(38), 1f));
        card.addView(btnRow);

        return card;
    }

    private View buildPerfCard() {
        LinearLayout card = makeCard("画面与性能引擎",
                "已默认开启大核绑核、零 Readback、240Hz 无锁 Vblank 与 100% 原生阴影");

        TextView lbl = new TextView(this);
        lbl.setText("渲染分辨率");
        lbl.setTextColor(COL_SUB);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        lbl.setPadding(0, 0, 0, dp(6));
        card.addView(lbl);

        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        String[] labels = {"720p 满帧", "900p 高清", "1080p 原生"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            Button b = new Button(this);
            b.setText(labels[i]);
            b.setAllCaps(false);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            b.setPadding(dp(6), dp(4), dp(6), dp(4));
            b.setOnClickListener(v -> {
                resPreset = idx;
                prefs.edit().putInt("res_preset", idx).apply();
                updateResButtons();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(38), 1f);
            if (i < 2) lp.rightMargin = dp(6);
            seg.addView(b, lp);
            resButtons[i] = b;
        }
        card.addView(seg);
        addSpacer(card, 10);

        cbTurnip = makeSwitch("Turnip 26.3 Vulkan 驱动（高通 Adreno 6/7/8 推荐）",
                prefs.getBoolean("turnip", true),
                (btn, checked) -> prefs.edit().putBoolean("turnip", checked).apply());
        cbDrawPipe = makeSwitch("双线程 DrawPipe 并行录制（大核加速 +20~35% 帧率）",
                prefs.getBoolean("draw_pipe", true),
                (btn, checked) -> prefs.edit().putBoolean("draw_pipe", checked).apply());
        cbGsr2 = makeSwitch("GSR2 画面锐化升采样（720p/900p 可选开启）",
                prefs.getBoolean("gsr2", false),
                (btn, checked) -> prefs.edit().putBoolean("gsr2", checked).apply());
        cbFrameStats = makeSwitch("输出帧率与性能剖析日志（BB_FRAME_STATS）",
                prefs.getBoolean("frame_stats", false),
                (btn, checked) -> prefs.edit().putBoolean("frame_stats", checked).apply());

        card.addView(cbTurnip);
        card.addView(cbDrawPipe);
        card.addView(cbGsr2);
        card.addView(cbFrameStats);

        updateResButtons();
        return card;
    }

    private View buildCacheCard() {
        LinearLayout card = makeCard("着色器缓存 & 自定义加载图",
                "支持读取外置着色器缓存文件夹、一键导出备份，以及自定义 PV/加载界面图片目录");

        tvShaderPath = addPathRow(card, "着色器缓存目录", "选择", v -> pick(REQ_SHADER));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(4), 0, dp(8));

        Button btnSeed = makeActionBtn("释放内置预热缓存", COL_MIKU, false);
        btnSeed.setOnClickListener(v -> seedBundledShaderCacheAsync(true));
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, dp(36), 1f);
        lp1.rightMargin = dp(6);
        row.addView(btnSeed, lp1);

        Button btnExport = makeActionBtn("导出缓存 ZIP", COL_GREEN, false);
        btnExport.setOnClickListener(v -> exportShaderCacheAsync());
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, dp(36), 1f);
        lp2.rightMargin = dp(6);
        row.addView(btnExport, lp2);

        Button btnDefaultCache = makeActionBtn("用默认目录", COL_SUB, false);
        btnDefaultCache.setOnClickListener(v -> {
            customShaderDir = null;
            prefs.edit().remove("shader_dir").apply();
            refreshUiState();
            toast("已恢复默认数据目录着色器缓存");
        });
        row.addView(btnDefaultCache, new LinearLayout.LayoutParams(0, dp(36), 0.85f));
        card.addView(row);

        tvShotPath = addPathRow(card, "加载界面截图目录（JPG/PNG）", "选择", v -> pick(REQ_SHOTS));

        return card;
    }

    private View buildLogCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(roundRect(COL_CARD, COL_BORDER, 14));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        tvStatus = new TextView(this);
        tvStatus.setText("运行日志 · 画面帧数: 0");
        tvStatus.setTextColor(COL_TEXT);
        tvStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvStatus.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(tvStatus, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        tvLogToggle = new TextView(this);
        tvLogToggle.setText("展开 ▾");
        tvLogToggle.setTextColor(COL_MIKU);
        tvLogToggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvLogToggle.setPadding(dp(8), dp(4), dp(4), dp(4));
        header.addView(tvLogToggle);

        header.setOnClickListener(v -> {
            logExpanded = !logExpanded;
            tvLogToggle.setText(logExpanded ? "收起 ▴" : "展开 ▾");
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) logContainer.getLayoutParams();
            lp.height = logExpanded ? dp(240) : dp(96);
            logContainer.setLayoutParams(lp);
        });
        card.addView(header);

        logContainer = new LinearLayout(this);
        logContainer.setOrientation(LinearLayout.VERTICAL);
        logContainer.setPadding(dp(10), dp(8), dp(10), dp(8));
        logContainer.setBackground(roundRect(COL_CARD_INNER, COL_BORDER, 10));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(96));
        clp.topMargin = dp(8);

        tvLog = new TextView(this);
        tvLog.setTextColor(0xFFCBD5E1);
        tvLog.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tvLog.setTypeface(Typeface.MONOSPACE);
        tvLog.setTextIsSelectable(true);

        logScroll = new ScrollView(this);
        logScroll.addView(tvLog);
        logContainer.addView(logScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));

        card.addView(logContainer, clp);
        return card;
    }

    private View buildBottomBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(dp(16), dp(10), dp(16), dp(14));
        bar.setBackgroundColor(0xFF0D1425);

        btnStart = new Button(this);
        btnStart.setText("▶  启动游戏");
        btnStart.setAllCaps(false);
        btnStart.setTextColor(0xFF041318);
        btnStart.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        btnStart.setTypeface(Typeface.DEFAULT_BOLD);
        btnStart.setBackground(gradRect(COL_MIKU, COL_MIKU_DARK, 0, 12));
        btnStart.setOnClickListener(v -> startGame());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, dp(48), 1f);
        slp.rightMargin = dp(10);
        bar.addView(btnStart, slp);

        btnStop = new Button(this);
        btnStop.setText("■ 停止");
        btnStop.setAllCaps(false);
        btnStop.setTextColor(COL_PINK);
        btnStop.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        btnStop.setTypeface(Typeface.DEFAULT_BOLD);
        btnStop.setBackground(roundRect(0x22E84393, COL_PINK, 12));
        btnStop.setOnClickListener(v -> {
            if (proc != null) {
                proc.destroy();
                append("已请求停止游戏进程。\n");
            }
        });
        bar.addView(btnStop, new LinearLayout.LayoutParams(dp(92), dp(48)));
        return bar;
    }

    private TextView addPathRow(LinearLayout parent, String title, String btnLabel,
                                View.OnClickListener click) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(10), dp(8), dp(8), dp(8));
        box.setBackground(roundRect(COL_CARD_INNER, COL_BORDER, 10));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        blp.bottomMargin = dp(8);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(COL_SUB);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        left.addView(t);

        TextView val = new TextView(this);
        val.setTextColor(COL_TEXT);
        val.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        val.setSingleLine(true);
        val.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        left.addView(val);

        box.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button b = new Button(this);
        b.setText(btnLabel);
        b.setAllCaps(false);
        b.setTextColor(COL_MIKU);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setPadding(dp(10), 0, dp(10), 0);
        b.setBackground(roundRect(0x1F39C5BB, COL_MIKU, 8));
        b.setOnClickListener(click);
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(34));
        btnLp.leftMargin = dp(8);
        box.addView(b, btnLp);

        parent.addView(box, blp);
        return val;
    }

    private Button makeActionBtn(String label, int color, boolean filled) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(dp(6), 0, dp(6), 0);
        if (filled) {
            b.setTextColor(0xFF041318);
            b.setBackground(roundRect(color, 0, 10));
        } else {
            b.setTextColor(color);
            int bg = (color & 0x00FFFFFF) | 0x1A000000;
            b.setBackground(roundRect(bg, color, 10));
        }
        return b;
    }

    private CheckBox makeSwitch(String text, boolean initial,
                                android.widget.CompoundButton.OnCheckedChangeListener listener) {
        CheckBox cb = new CheckBox(this);
        cb.setText(text);
        cb.setTextColor(COL_TEXT);
        cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        cb.setChecked(initial);
        cb.setPadding(dp(6), dp(6), dp(4), dp(6));
        cb.setOnCheckedChangeListener(listener);
        return cb;
    }

    private void addSpacer(LinearLayout parent, int heightDp) {
        View v = new View(this);
        parent.addView(v, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(heightDp)));
    }

    private void updateResButtons() {
        for (int i = 0; i < 3; i++) {
            boolean active = (i == resPreset);
            resButtons[i].setTextColor(active ? 0xFF041318 : COL_SUB);
            resButtons[i].setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            resButtons[i].setBackground(active
                    ? roundRect(COL_MIKU, 0, 10)
                    : roundRect(COL_CARD_INNER, COL_BORDER, 10));
        }
    }

    private boolean hasStoragePermission() {
        if (Build.VERSION.SDK_INT >= 30) {
            return Environment.isExternalStorageManager();
        }
        return true;
    }

    /** Scan sce_sys/param.sfo for PS4 Title ID (e.g. CUSA08053, CUSA06093, CUSA06211). */
    private String detectTitleId(File gameDir) {
        if (gameDir == null || !gameDir.isDirectory()) return null;
        File sfo = new File(gameDir, "sce_sys/param.sfo");
        if (!sfo.isFile() || !sfo.canRead()) return null;
        try (FileInputStream fis = new FileInputStream(sfo)) {
            byte[] buf = new byte[(int) Math.min(sfo.length(), 65536)];
            int n = fis.read(buf);
            if (n <= 0) return null;
            String ascii = new String(buf, 0, n, StandardCharsets.ISO_8859_1);
            Matcher m = Pattern.compile("CUSA[0-9]{5}").matcher(ascii);
            if (m.find()) return m.group(0);
        } catch (Exception ignored) {}
        return null;
    }

    private File activeShaderCacheDir() {
        if (customShaderDir != null && !customShaderDir.isEmpty()) {
            return new File(customShaderDir);
        }
        return new File(dataDir, "user/cache/" + BUNDLED_TITLE_ID + "-arm64");
    }

    private int countCacheFiles(File dir) {
        if (dir == null || !dir.isDirectory()) return 0;
        String[] list = dir.list();
        return list == null ? 0 : list.length;
    }

    private void refreshUiState() {
        boolean permOk = hasStoragePermission();
        setPill(pillPerm, permOk ? "✓ 存储已授权" : "! 需授权存储", permOk ? COL_GREEN : COL_AMBER);
        btnPerm.setText(permOk ? "存储权限已就绪 ✓" : "授权全部文件权限");

        tvGamePath.setText(gamePath == null ? "未选择（请选择含 eboot.bin 的游戏目录）" : gamePath);
        tvDataPath.setText(dataDir.getPath());
        tvAotPath.setText(customAotDir == null ? "内置 " + BUNDLED_TITLE_ID + " (日/港中 DX)" : customAotDir);

        File shaderDir = activeShaderCacheDir();
        int cacheCount = countCacheFiles(shaderDir);
        tvShaderPath.setText((customShaderDir == null ? "[默认] " : "[外置] ")
                + shaderDir.getPath() + " (" + cacheCount + " 文件)");
        tvShotPath.setText(screenshotDir);

        if (gamePath == null) {
            setPill(pillRegion, "未选游戏目录", COL_MUTED);
        } else {
            String tid = detectTitleId(new File(gamePath));
            if (tid == null) {
                setPill(pillRegion, "已选目录（未检出 SFO）", COL_AMBER);
            } else if (BUNDLED_TITLE_ID.equals(tid) || customAotDir != null) {
                setPill(pillRegion, "✓ " + tid + (customAotDir != null ? " (外置AOT)" : " 匹配"), COL_GREEN);
            } else {
                setPill(pillRegion, "! " + tid + " 需外置AOT", COL_AMBER);
            }
        }

        if (cacheCount >= 100) {
            setPill(pillShader, "⚡ 着色器缓存 " + cacheCount + " 文件", COL_MIKU);
        } else {
            setPill(pillShader, "⚡ 内置 468 缓存就绪", COL_MIKU);
        }
    }

    private void toast(String msg) {
        runOnUiThread(() -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show());
    }

    private void requestStorage() {
        if (Build.VERSION.SDK_INT >= 23) {
            requestPermissions(new String[]{
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
                    android.Manifest.permission.READ_EXTERNAL_STORAGE}, 7);
        }
        if (Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager()) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception ignored) {}
        }
        append("已请求存储权限。\n");
    }

    private void pick(int req) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(i, req);
    }

    private String uriToPath(Uri uri) {
        if (uri == null || !"com.android.externalstorage.documents".equals(uri.getAuthority())) return null;
        String doc = DocumentsContract.getTreeDocumentId(uri);
        if (!doc.contains(":")) return null;
        String base = Environment.getExternalStorageDirectory().getPath();
        String rel = doc.substring(doc.indexOf(':') + 1);
        String vol = doc.substring(0, doc.indexOf(':'));
        if (!"primary".equals(vol)) base = "/storage/" + vol;
        return rel.isEmpty() ? base : (base + "/" + rel);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {}
        String path = uriToPath(uri);
        if (path == null) {
            append("请选择本机存储里的文件夹（网盘目录不支持）。\n");
            return;
        }
        if (req == REQ_GAME) {
            gamePath = path;
            prefs.edit().putString("game", path).apply();
            String tid = detectTitleId(new File(path));
            append("游戏目录: " + path + (tid != null ? " (识别地区码: " + tid + ")" : "") + "\n");
            if (tid != null && !BUNDLED_TITLE_ID.equals(tid) && customAotDir == null) {
                append("提示: 检测到非 " + BUNDLED_TITLE_ID + " 地区版本，请在「外置地区 AOT」中指定对应地区的 libbbaot.so + boot-linked.bin 目录。\n");
            }
        } else if (req == REQ_DATA) {
            dataDir = new File(path);
            prefs.edit().putString("data", path).apply();
            append("数据目录: " + path + "\n");
        } else if (req == REQ_AOT) {
            customAotDir = path;
            prefs.edit().putString("aot_dir", path).apply();
            append("外置地区 AOT 目录: " + path + "\n");
        } else if (req == REQ_SHADER) {
            customShaderDir = path;
            prefs.edit().putString("shader_dir", path).apply();
            append("外置着色器缓存目录: " + path + " (" + countCacheFiles(new File(path)) + " 文件)\n");
        } else if (req == REQ_SHOTS) {
            screenshotDir = path;
            prefs.edit().putString("shot_dir", path).apply();
            syncScreenshotDirToIni();
            append("自定义加载界面截图目录: " + path + "\n");
        }
        refreshUiState();
    }

    private void syncScreenshotDirToIni() {
        try {
            if (!dataDir.isDirectory()) dataDir.mkdirs();
            File ini = new File(dataDir, "bbport.ini");
            StringBuilder sb = new StringBuilder();
            boolean replaced = false;
            if (ini.isFile()) {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(new FileInputStream(ini), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        if (line.trim().startsWith("screenshot_dir=")) {
                            sb.append("screenshot_dir=").append(screenshotDir).append('\n');
                            replaced = true;
                        } else {
                            sb.append(line).append('\n');
                        }
                    }
                }
            }
            if (!replaced) sb.append("screenshot_dir=").append(screenshotDir).append('\n');
            try (FileOutputStream fos = new FileOutputStream(ini)) {
                fos.write(sb.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }

    private int seedBundledShaderCacheSync(File targetDir, boolean overwrite) {
        int extracted = 0;
        try {
            if (!targetDir.isDirectory() && !targetDir.mkdirs()) return 0;
            try (InputStream is = getAssets().open("shadercache/CUSA08053-arm64.zip");
                 ZipInputStream zis = new ZipInputStream(is)) {
                byte[] buf = new byte[65536];
                ZipEntry e;
                while ((e = zis.getNextEntry()) != null) {
                    if (e.isDirectory()) continue;
                    String name = new File(e.getName()).getName();
                    File out = new File(targetDir, name);
                    if (!overwrite && out.isFile() && out.length() > 0) continue;
                    try (FileOutputStream fos = new FileOutputStream(out)) {
                        int n;
                        while ((n = zis.read(buf)) > 0) fos.write(buf, 0, n);
                    }
                    extracted++;
                }
            }
        } catch (Exception e) {
            append("内置着色器缓存释放跳过: " + e.getMessage() + "\n");
        }
        return extracted;
    }

    private void seedBundledShaderCacheAsync(boolean overwrite) {
        new Thread(() -> {
            File target = activeShaderCacheDir();
            int n = seedBundledShaderCacheSync(target, overwrite);
            append("着色器缓存已释放 " + n + " 个文件至 " + target.getPath() + "\n");
            runOnUiThread(this::refreshUiState);
            toast("已释放 " + n + " 个预热着色器缓存文件");
        }, "diva-cache-seed").start();
    }

    private void exportShaderCacheAsync() {
        new Thread(() -> {
            File src = activeShaderCacheDir();
            File[] files = src.listFiles();
            if (files == null || files.length == 0) {
                toast("当前着色器缓存为空");
                return;
            }
            File outZip = new File(Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS), "DIVA-ShaderCache-CUSA08053.zip");
            int count = 0;
            try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(outZip))) {
                byte[] buf = new byte[65536];
                for (File f : files) {
                    if (!f.isFile()) continue;
                    zos.putNextEntry(new ZipEntry(f.getName()));
                    try (FileInputStream fis = new FileInputStream(f)) {
                        int n;
                        while ((n = fis.read(buf)) > 0) zos.write(buf, 0, n);
                    }
                    zos.closeEntry();
                    count++;
                }
                append("已导出 " + count + " 个着色器缓存文件至: " + outZip.getPath() + "\n");
                toast("已导出 " + count + " 个缓存文件至 Download/");
            } catch (Exception e) {
                append("导出着色器缓存失败: " + e + "\n");
                toast("导出失败: " + e.getMessage());
            }
        }, "diva-cache-export").start();
    }

    private void append(final String s) {
        runOnUiThread(() -> {
            if (tvLog.length() > 32000) {
                tvLog.setText(tvLog.getText().subSequence(
                        tvLog.length() - 16000, tvLog.length()).toString());
            }
            tvLog.append(s);
            logScroll.post(() -> logScroll.fullScroll(ScrollView.FOCUS_DOWN));
        });
    }

    private File extractAsset(String assetName, File destination) throws Exception {
        File parent = destination.getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs()) {
            throw new java.io.IOException("Cannot create " + parent);
        }
        File temp = File.createTempFile("payload-", ".tmp", parent);
        try {
            try (InputStream in = getAssets().open(assetName);
                 FileOutputStream out = new FileOutputStream(temp)) {
                byte[] buffer = new byte[1 << 20];
                int n;
                while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
                out.getFD().sync();
            }
            android.system.Os.rename(temp.getPath(), destination.getPath());
            return destination;
        } catch (Exception e) {
            temp.delete();
            throw new Exception("释放内置文件失败: " + assetName, e);
        }
    }

    private File requirePayload(String name, File aotOverrideDir, File explicitDir,
                                File gameFile, String assetName) throws Exception {
        if (aotOverrideDir != null) {
            File ov = new File(aotOverrideDir, name);
            if (ov.isFile() && ov.canRead() && ov.length() > 0) return ov;
        }
        File selected = new File(explicitDir, name);
        if (selected.isFile() && selected.canRead() && selected.length() > 0) return selected;
        if (gameFile.isFile() && gameFile.canRead() && gameFile.length() > 0) return gameFile;
        return extractAsset(assetName, new File(getFilesDir(), "payload/" + name));
    }

    private static void copyFile(File src, File dst) throws Exception {
        try (InputStream in = new FileInputStream(src);
             FileOutputStream os = new FileOutputStream(dst)) {
            byte[] buf = new byte[1 << 20];
            int n;
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            os.getFD().sync();
        }
    }

    private void startGame() {
        if (starting || (proc != null && proc.isAlive())) {
            append("游戏正在运行，返回游戏画面。\n");
            if (proc != null && proc.isAlive()) {
                startActivity(new Intent(this, DisplayActivity.class));
            }
            return;
        }
        if (gamePath == null) {
            toast("请先选择游戏文件夹");
            append("请先选择游戏文件夹。\n");
            return;
        }
        final File game = new File(gamePath);
        final File work = dataDir;
        final File aotOverride = (customAotDir != null && !customAotDir.isEmpty())
                ? new File(customAotDir) : null;
        final boolean turnipEnabled = cbTurnip.isChecked();
        final boolean drawPipeEnabled = cbDrawPipe.isChecked();
        final boolean gsr2Enabled = cbGsr2.isChecked();
        final boolean frameStatsEnabled = cbFrameStats.isChecked();
        final int chosenRes = resPreset;

        starting = true;
        btnStart.setText("正在启动…");
        new Thread(() -> {
            Process running = null;
            try {
                if (!new File(game, "eboot.bin").canRead()) {
                    throw new Exception("找不到或不能读取 eboot.bin，请选择游戏根目录并授予存储权限。");
                }
                if ((!work.isDirectory() && !work.mkdirs()) || !work.canWrite()) {
                    throw new Exception("数据目录不可写：" + work);
                }
                long freeBytes = new android.os.StatFs(getFilesDir().getPath()).getAvailableBytes();
                if (freeBytes < 400L * 1024L * 1024L) {
                    throw new Exception("应用私有存储至少需要 400 MiB 空闲空间。");
                }
                String nld = getApplicationInfo().nativeLibraryDir;
                File exe = new File(nld, "libbbprobe.so");
                if (!exe.canExecute()) throw new Exception("APK 未包含可执行 Android ARM64 运行时。");

                // Auto-seed bundled warm shader cache if user cache is empty
                File shaderDir = activeShaderCacheDir();
                if (countCacheFiles(shaderDir) < 50) {
                    int seeded = seedBundledShaderCacheSync(shaderDir, false);
                    if (seeded > 0) {
                        append("已自动预装 " + seeded + " 个预热着色器缓存文件（含 driver.vkcache）。\n");
                    }
                }
                syncScreenshotDirToIni();

                File buildData = new File(game, ".bbwork/data");
                File boot = requirePayload("boot-linked.bin", aotOverride, work,
                        new File(buildData, "boot-linked.bin"), "payload/boot-linked.bin");
                File content = requirePayload("content.bin", aotOverride, work,
                        new File(buildData, "content.bin"), "payload/content.bin");
                File aotSrc = requirePayload("libbbaot.so", aotOverride, work,
                        new File(new File(game, "aot"), "libbbaot.so"), "payload/libbbaot.so");

                File privateRoot = getFilesDir().getCanonicalFile();
                File aot = aotSrc.getCanonicalPath().startsWith(privateRoot.getPath() + File.separator)
                        ? aotSrc : new File(privateRoot, "libbbaot.so");
                if (aot != aotSrc) {
                    File staged = File.createTempFile("aot-", ".tmp", privateRoot);
                    try {
                        copyFile(aotSrc, staged);
                        android.system.Os.rename(staged.getPath(), aot.getPath());
                    } finally {
                        if (staged.exists()) staged.delete();
                    }
                }

                File logFile = new File(work, "diva-boot.log");
                String sockPath = new File(getFilesDir(), "bbpresent.sock").getPath();
                String present = BbPresent.listen(sockPath, new File(work, "bbpresent-diag.log").getPath());
                if (!"present running".equals(present)) throw new Exception(present);

                VirtualPad.writeSnapshot(padFile(this), "\n");
                String resStr = (chosenRes == 0) ? "1280x720" : (chosenRes == 1 ? "1600x900" : "1920x1080");
                append("启动 ARM64 原生运行时 | 分辨率: " + resStr
                        + " | DrawPipe: " + (drawPipeEnabled ? "开" : "关")
                        + " | 着色器缓存: " + shaderDir.getPath() + "\n");

                ProcessBuilder pb = new ProcessBuilder(
                        exe.getPath(), boot.getPath(), "--app0", game.getPath(),
                        "--content-profile", content.getPath(), "--timeout", "0");
                String home = getFilesDir().getPath();
                pb.environment().put("LD_LIBRARY_PATH", nld);
                pb.environment().put("HOME", home);
                pb.environment().put("XDG_DATA_HOME", home);
                pb.environment().put("XDG_CONFIG_HOME", home);
                pb.environment().put("XDG_CACHE_HOME", home);
                pb.environment().put("TMPDIR", home);
                pb.environment().put("BB_AOT", aot.getPath());
                if (turnipEnabled) {
                    File turnip = extractAsset("driver/libvulkan_freedreno.so",
                            new File(getFilesDir(), "vulkan/libvulkan_freedreno.so"));
                    pb.environment().put("BB_VULKAN_DRIVER", turnip.getPath());
                } else {
                    pb.environment().remove("BB_VULKAN_DRIVER");
                }
                pb.environment().put("BB_PRESENT_SOCKET", sockPath);
                File audioFifo = new File(getFilesDir(), "audio.fifo");
                append("音频: " + AudioBridge.start(audioFifo) + "\n");
                pb.environment().put("BB_AUDIO_FIFO", audioFifo.getPath());
                pb.environment().put("BB_PAD_FILE", padFile(this).getPath());
                pb.environment().put("BB_PAD_QUIET", "1");
                pb.environment().put("BB_ANDROID_INPUT", "1");

                File saveDlgDir = SaveDialogBridge.initDir(this);
                pb.environment().put("BB_SAVEDLG_DIR", saveDlgDir.getPath());
                pb.environment().put("BB_SAVEDLG_TIMEOUT", "600");
                pb.environment().put("BB_IMPORT_STUBS", "1");

                // v21 Optimal Performance & Shader Cache Env
                pb.environment().put("BB_DRAW_PIPE", drawPipeEnabled ? "1" : "0");
                pb.environment().put("BB_FAST_CLEAR_CS", "1");
                pb.environment().put("BB_VBLANK_HZ", "240");
                pb.environment().put("BB_READBACKS", "0");
                pb.environment().put("BB_PIPELINE_CACHE", "1");
                pb.environment().put("BB_ASYNC_PIPELINES", "1");
                pb.environment().put("BB_SHADER_CACHE_DIR", shaderDir.getPath());
                pb.environment().put("BB_RENDER_RES", resStr);
                if (gsr2Enabled) {
                    pb.environment().put("BB_UPSCALER", "gsr2");
                    pb.environment().put("BB_UPSCALE_PRESET", "3");
                } else {
                    pb.environment().put("BB_UPSCALER", "none");
                }
                if (frameStatsEnabled) {
                    pb.environment().put("BB_FRAME_STATS", "1");
                }
                if (screenshotDir != null && !screenshotDir.isEmpty()) {
                    pb.environment().put("BB_SCREENSHOT_DIR", screenshotDir);
                }

                pb.redirectErrorStream(true);
                pb.directory(work);
                proc = running = pb.start();
                final Process session = running;
                runOnUiThread(() -> {
                    btnStart.setText("▶  返回游戏画面");
                    startActivity(new Intent(this, DisplayActivity.class));
                });
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        tvStatus.setText("运行日志 · 画面帧数: " + BbPresent.framesIfLoaded()
                                + (session.isAlive() ? " (运行中)" : " (已退出)"));
                        if (session.isAlive()) handler.postDelayed(this, 2000);
                    }
                });
                try (FileOutputStream fos = new FileOutputStream(logFile);
                     BufferedReader br = new BufferedReader(new InputStreamReader(running.getInputStream()))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        fos.write((line + "\n").getBytes(StandardCharsets.UTF_8));
                        append(line + "\n");
                    }
                }
                append("进程退出 code=" + running.waitFor() + "\n日志: " + logFile.getPath() + "\n");
            } catch (Exception | LinkageError e) {
                append("错误: " + e + "\n");
                toast("启动失败: " + e.getMessage());
            } finally {
                if (running != null && running.isAlive()) running.destroy();
                AudioBridge.stop();
                BbPresent.setHold(true);
                BbPresent.surface(null);
                proc = null;
                runOnUiThread(() -> {
                    starting = false;
                    btnStart.setText("▶  启动游戏");
                    refreshUiState();
                });
            }
        }, "diva-runtime").start();
    }
}
