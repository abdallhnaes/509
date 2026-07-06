package com.kafrdrian.derby;

import android.app.Activity;
import android.os.Bundle;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.MediaStore;
import android.util.Base64;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private final int BG = Color.rgb(8, 10, 13);
    private final int TOP = Color.rgb(16, 32, 28);
    private final int CARD = Color.rgb(18, 24, 24);
    private final int CARD2 = Color.rgb(20, 82, 63);
    private final int GOLD = Color.rgb(255, 155, 48);
    private final int CYAN = Color.rgb(90, 226, 166);
    private final int RED = Color.rgb(231, 76, 60);
    private final int BLUE2 = Color.rgb(34, 139, 96);
    private final int MINT = Color.rgb(186, 255, 210);
    private final int VIOLET = Color.rgb(122, 92, 255);
    private final int LIME = Color.rgb(57, 255, 136);
    private final String MAIN_PIN = "5135";
    private final String TEAM2_PIN = "2222";
    private final String FIREBASE_DB_URL = "https://dirbi-1961b-default-rtdb.europe-west1.firebasedatabase.app";
    private static final int PICK_PLAYER_PHOTO = 9019;
    private static final int PICK_TEAM_LOGO = 9020;
    private Team pendingPhotoTeam;
    private Player pendingPhotoPlayer;
    private Team pendingLogoTeam;
    private boolean pendingLogoFirst;

    private SharedPreferences sp;
    private LinearLayout root;
    private int role = 0;
    private Team teamA, teamB;
    private String nextDate = "", nextTime = "", nextPlace = "", nextNote = "";
    private boolean hideA = false, hideB = false;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("derby_kafrdrian_pro_v17", MODE_PRIVATE);
        initDefaults();
        loadLocal();
        pullFirebase(() -> showLanding());
    }


    @Override


    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;

        Uri uri = data.getData();
        try {
            final int flags = data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION;
            try { getContentResolver().takePersistableUriPermission(uri, flags); } catch (Exception ignored) {}

            if (requestCode == PICK_PLAYER_PHOTO && pendingPhotoPlayer != null) {
                String encoded = imageUriToBase64(uri, 360, 76);
                if (encoded.length() < 20) {
                    Toast.makeText(this, "تعذر قراءة صورة اللاعب", Toast.LENGTH_SHORT).show();
                    return;
                }

                pendingPhotoPlayer.photoBase64 = encoded;
                replacePlayerById(pendingPhotoTeam, pendingPhotoPlayer);
                cachePlayerPhoto(pendingPhotoPlayer);
                saveAllAndSync();
                Toast.makeText(this, "تم حفظ صورة اللاعب وظهورها في التشكيلة", Toast.LENGTH_SHORT).show();
                showPlayerProfile(pendingPhotoTeam, pendingPhotoPlayer, true);
                return;
            }

            if (requestCode == PICK_TEAM_LOGO && pendingLogoTeam != null) {
                String encoded = imageUriToBase64(uri, 420, 78);
                if (encoded.length() < 20) {
                    Toast.makeText(this, "تعذر قراءة شعار الفريق", Toast.LENGTH_SHORT).show();
                    return;
                }

                pendingLogoTeam.logoBase64 = encoded;
                cacheTeamLogo(pendingLogoTeam);
                saveAllAndSync();
                Toast.makeText(this, "تم حفظ شعار الفريق", Toast.LENGTH_SHORT).show();
                showTeamPage(pendingLogoTeam, pendingLogoFirst, true);
            }
        } catch (Exception e) {
            Toast.makeText(this, "لم يتم حفظ الصورة، جرّب صورة أخرى", Toast.LENGTH_LONG).show();
        }
    }





    private void choosePlayerPhoto(Team team, Player player) {
        pendingPhotoTeam = team;
        pendingPhotoPlayer = player;

        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);

        startActivityForResult(Intent.createChooser(intent, "اختر صورة اللاعب"), PICK_PLAYER_PHOTO);
    }

    private void chooseTeamLogo(Team team, boolean first) {
        pendingLogoTeam = team;
        pendingLogoFirst = first;

        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);

        startActivityForResult(Intent.createChooser(intent, "اختر شعار الفريق"), PICK_TEAM_LOGO);
    }

    private String imageUriToBase64(Uri uri, int size, int quality) throws Exception {
        InputStream is = getContentResolver().openInputStream(uri);
        Bitmap original = BitmapFactory.decodeStream(is);
        if (is != null) is.close();

        if (original == null) return "";

        Bitmap scaled = scaleCenterCrop(original, size, size);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out);
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
    }



    private Bitmap scaleCenterCrop(Bitmap src, int newW, int newH) {
        int w = src.getWidth(), h = src.getHeight();
        float scale = Math.max(newW / (float) w, newH / (float) h);
        int sw = Math.round(w * scale), sh = Math.round(h * scale);
        Bitmap scaled = Bitmap.createScaledBitmap(src, sw, sh, true);
        int x = Math.max(0, (sw - newW) / 2);
        int y = Math.max(0, (sh - newH) / 2);
        return Bitmap.createBitmap(scaled, x, y, newW, newH);
    }

    private ImageView playerAvatar(Player p, int sizeDp) {
        int size = dp(sizeDp);
        ImageView img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setImageBitmap(playerAvatarBitmap(p, size));
        img.setBackground(bg(Color.rgb(6, 16, 36), size / 2, GOLD, 2));
        img.setPadding(dp(2), dp(2), dp(2), dp(2));
        return img;
    }


    private ImageView teamLogoView(Team t, int sizeDp) {
        int size = dp(sizeDp);
        ImageView img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setImageBitmap(teamLogoBitmap(t, size));
        img.setBackground(bg(Color.rgb(10, 16, 16), size / 2, GOLD, 2));
        img.setPadding(dp(2), dp(2), dp(2), dp(2));
        return img;
    }

    private Bitmap teamLogoBitmap(Team t, int sizePx) {
        try {
            if (t != null && t.logoBase64 != null && t.logoBase64.length() > 50) {
                byte[] bytes = Base64.decode(t.logoBase64, Base64.DEFAULT);
                Bitmap src = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (src != null) return circleBitmap(scaleCenterCrop(src, sizePx, sizePx), sizePx);
            }
        } catch (Exception ignored) {}

        Bitmap b = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint pnt = new Paint(Paint.ANTI_ALIAS_FLAG);

        pnt.setColor(Color.rgb(18, 82, 60));
        c.drawCircle(sizePx / 2f, sizePx / 2f, sizePx * .47f, pnt);

        pnt.setStyle(Paint.Style.STROKE);
        pnt.setStrokeWidth(Math.max(3, sizePx * .035f));
        pnt.setColor(Color.rgb(255, 155, 48));
        c.drawCircle(sizePx / 2f, sizePx / 2f, sizePx * .43f, pnt);

        pnt.setStyle(Paint.Style.FILL);
        pnt.setColor(Color.WHITE);
        pnt.setTypeface(Typeface.DEFAULT_BOLD);
        pnt.setTextAlign(Paint.Align.CENTER);
        pnt.setTextSize(sizePx * .30f);
        String txt = t == null ? "⚽" : (t.icon == null || t.icon.isEmpty() ? "⚽" : t.icon);
        c.drawText(txt, sizePx / 2f, sizePx * .60f, pnt);
        return b;
    }

    private Bitmap playerAvatarBitmap(Player p, int sizePx) {
        try {
            if (p != null && p.photoBase64 != null && p.photoBase64.length() > 50) {
                byte[] bytes = Base64.decode(p.photoBase64, Base64.DEFAULT);
                Bitmap src = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (src != null) return circleBitmap(scaleCenterCrop(src, sizePx, sizePx), sizePx);
            }
        } catch (Exception ignored) {}

        Bitmap b = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint pnt = new Paint(Paint.ANTI_ALIAS_FLAG);
        pnt.setColor(positionColor(p == null ? "" : p.position));
        c.drawCircle(sizePx / 2f, sizePx / 2f, sizePx * .47f, pnt);
        pnt.setStyle(Paint.Style.STROKE);
        pnt.setStrokeWidth(Math.max(3, sizePx * .035f));
        pnt.setColor(Color.WHITE);
        c.drawCircle(sizePx / 2f, sizePx / 2f, sizePx * .44f, pnt);
        pnt.setStyle(Paint.Style.FILL);
        pnt.setColor(Color.WHITE);
        pnt.setTypeface(Typeface.DEFAULT_BOLD);
        pnt.setTextAlign(Paint.Align.CENTER);
        pnt.setTextSize(sizePx * .30f);
        String txt = p == null ? "?" : String.valueOf(Math.max(1, p.number));
        c.drawText(txt, sizePx / 2f, sizePx * .60f, pnt);
        return b;
    }

    private Bitmap circleBitmap(Bitmap src, int sizePx) {
        Bitmap out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint pnt = new Paint(Paint.ANTI_ALIAS_FLAG);
        c.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, pnt);
        pnt.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        c.drawBitmap(src, 0, 0, pnt);
        pnt.setXfermode(null);
        return out;
    }

    private void cachePlayerPhoto(Player p) {
        if (p == null || p.id == null || p.photoBase64 == null || p.photoBase64.length() < 20) return;
        sp.edit().putString("player_photo_" + p.id, p.photoBase64).apply();
    }


    private void cachePhotosFromPlayers() {
        for (Player p : allPlayers()) {
            cachePlayerPhoto(p);
        }
        cacheTeamLogos();
    }



    private void restorePhotoCache() {
        for (Player p : allPlayers()) {
            if (p == null || p.id == null) continue;
            String cached = sp.getString("player_photo_" + p.id, "");
            if ((p.photoBase64 == null || p.photoBase64.length() < 20) && cached.length() > 20) {
                p.photoBase64 = cached;
            }
        }
        restoreTeamLogoCache();
    }



    private void cacheTeamLogo(Team t) {
        if (t == null || t.id == null || t.logoBase64 == null || t.logoBase64.length() < 20) return;
        sp.edit().putString("team_logo_" + t.id, t.logoBase64).apply();
    }

    private void cacheTeamLogos() {
        cacheTeamLogo(teamA);
        cacheTeamLogo(teamB);
    }

    private void restoreTeamLogoCache() {
        Team[] teams = new Team[]{teamA, teamB};
        for (Team t : teams) {
            if (t == null || t.id == null) continue;
            String cached = sp.getString("team_logo_" + t.id, "");
            if ((t.logoBase64 == null || t.logoBase64.length() < 20) && cached.length() > 20) {
                t.logoBase64 = cached;
            }
        }
    }

    private void replacePlayerById(Team team, Player player) {
        if (team == null || player == null) return;
        for (int i = 0; i < team.players.size(); i++) {
            if (team.players.get(i).id.equals(player.id)) {
                team.players.set(i, player);
                return;
            }
        }
    }



    private void initDefaults() {
        teamA = new Team("كفردريان", "🟦");
        teamB = new Team("الفريق الثاني", "⬛");
        String[] aNames = {"ابو الليث","حسونة","عبدالله","عبدالخالق","سلوم","جليبيب","ابو احمد","يوسف","مصطفى عثمان","محمد","عمر","أحمد"};
        String[] bNames = {"حارس الفريق","مدافع أول","مدافع ثاني","مدافع ثالث","محور","وسط أيمن","وسط أيسر","مهاجم","بديل أول","بديل ثاني","لاعب 11","لاعب 12"};
        String[] pos = {"حارس","مدافع","مدافع","مدافع","وسط","وسط","وسط","مهاجم","بديل","بديل","وسط","مهاجم"};
        for (int i=0;i<aNames.length;i++) teamA.players.add(new Player(aNames[i], i+1, pos[i], 18+i%8));
        for (int i=0;i<bNames.length;i++) teamB.players.add(new Player(bNames[i], i+1, pos[i], 18+i%8));
        for (int i=0;i<8;i++) { teamA.lineup[i] = teamA.players.get(i).id; teamB.lineup[i] = teamB.players.get(i).id; }
    }



    private void base() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(9), dp(9), dp(9), dp(9));
        GradientDrawable page = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.rgb(8,10,13), Color.rgb(9,30,24), Color.rgb(5,7,9)}
        );
        root.setBackground(page);
        setContentView(root);
    }



    private TextView tv(String text, int spSize, int color, int style) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(spSize);
        t.setTextColor(color);
        t.setTypeface(Typeface.DEFAULT_BOLD, style);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(6), dp(5), dp(6), dp(5));
        return t;
    }



    private Button btn(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(13);
        b.setTextColor(Color.rgb(15, 18, 18));
        b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT_BOLD, Typeface.BOLD);
        b.setPadding(dp(6), 0, dp(6), 0);

        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.rgb(255, 178, 64), Color.rgb(255, 126, 45)}
        );
        gd.setCornerRadius(dp(14));
        gd.setStroke(dp(1), Color.rgb(255, 230, 170));
        b.setBackground(gd);
        if (android.os.Build.VERSION.SDK_INT >= 21) b.setElevation(dp(6));
        return b;
    }



    private EditText input(String val) {
        EditText e = new EditText(this);
        e.setText(val == null ? "" : val);
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(Color.rgb(160, 175, 200));
        e.setTextSize(16);
        e.setSingleLine(true);
        e.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        e.setPadding(dp(12), 0, dp(12), 0);
        e.setBackground(bg(Color.rgb(8, 20, 45), dp(16), Color.rgb(60, 92, 140), 1));
        return e;
    }

    private TextView label(String s) {
        TextView t = tv(s, 14, GOLD, Typeface.BOLD);
        t.setGravity(Gravity.RIGHT);
        return t;
    }

    private GradientDrawable bg(int color, int radius, int strokeColor, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        if (stroke > 0) g.setStroke(dp(stroke), strokeColor);
        return g;
    }


    private GradientDrawable glassGradient(int start, int end, int strokeColor, int radius) {
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{start, end}
        );
        gd.setCornerRadius(radius);
        gd.setStroke(dp(2), strokeColor);
        return gd;
    }





    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(12), dp(12), dp(12), dp(12));
        c.setBackground(glassGradient(
                Color.rgb(18, 24, 24),
                Color.rgb(18, 42, 35),
                Color.rgb(255, 155, 48),
                dp(16)
        ));
        if (android.os.Build.VERSION.SDK_INT >= 21) c.setElevation(dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(8), 0, dp(10));
        c.setLayoutParams(lp);
        return c;
    }





    private TextView section(String s) {
        TextView t = tv("▌ " + s, 18, Color.WHITE, Typeface.BOLD);
        t.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        t.setBackground(glassGradient(
                Color.rgb(19, 58, 44),
                Color.rgb(11, 25, 24),
                Color.rgb(255, 155, 48),
                dp(10)
        ));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(52));
        lp.setMargins(0, dp(14), 0, dp(7));
        t.setLayoutParams(lp);
        return t;
    }





    private void showLanding() {
        role = 0;
        loadLocal();
        base();

        Space top = new Space(this);
        root.addView(top, new LinearLayout.LayoutParams(1, dp(18)));

        LinearLayout cover = new LinearLayout(this);
        cover.setOrientation(LinearLayout.VERTICAL);
        cover.setGravity(Gravity.CENTER);
        cover.setPadding(dp(16), dp(24), dp(16), dp(24));
        cover.setBackground(glassGradient(
                Color.rgb(13, 19, 19),
                Color.rgb(21, 76, 54),
                Color.rgb(255, 155, 48),
                dp(16)
        ));
        if (android.os.Build.VERSION.SDK_INT >= 21) cover.setElevation(dp(10));

        cover.addView(tv("MATCH BROADCAST", 13, Color.rgb(255, 155, 48), Typeface.BOLD));
        cover.addView(tv("ديربي كفردريان", 34, Color.WHITE, Typeface.BOLD));
        cover.addView(tv("فرق • لاعبين • صور • تشكيلات • إحصائيات", 14, Color.rgb(220, 235, 225), Typeface.BOLD));

        LinearLayout vs = new LinearLayout(this);
        vs.setOrientation(LinearLayout.HORIZONTAL);
        vs.setGravity(Gravity.CENTER);
        vs.setPadding(0, dp(12), 0, dp(8));
        vs.addView(scoreMiniTeam(teamA, "TEAM A"), new LinearLayout.LayoutParams(0, dp(105), 1));
        TextView mid = tv("VS", 30, Color.rgb(255,155,48), Typeface.BOLD);
        mid.setBackground(bg(Color.rgb(8,10,13), dp(10), Color.WHITE, 1));
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(dp(86), dp(105));
        mp.setMargins(dp(8), 0, dp(8), 0);
        vs.addView(mid, mp);
        vs.addView(scoreMiniTeam(teamB, "TEAM B"), new LinearLayout.LayoutParams(0, dp(105), 1));
        cover.addView(vs);

        DerbyStats s = derbyStats();
        LinearLayout stat = new LinearLayout(this);
        stat.setOrientation(LinearLayout.HORIZONTAL);
        stat.addView(tinyStat("المباريات", ""+s.played, "📅"), new LinearLayout.LayoutParams(0, dp(92), 1));
        stat.addView(tinyStat("الأهداف", ""+(s.gA+s.gB), "🥅"), new LinearLayout.LayoutParams(0, dp(92), 1));
        stat.addView(tinyStat("اللاعبين", ""+(teamA.players.size()+teamB.players.size()), "👥"), new LinearLayout.LayoutParams(0, dp(92), 1));
        cover.addView(stat);

        Button open = btn("فتح التطبيق");
        Button admin = btn("لوحة الإدارة");
        open.setOnClickListener(v -> showHome());
        admin.setOnClickListener(v -> showManagerGate());
        cover.addView(open, new LinearLayout.LayoutParams(-1, dp(60)));
        cover.addView(admin, new LinearLayout.LayoutParams(-1, dp(60)));

        root.addView(cover);
    }





    private LinearLayout tinyStat(String title, String value, String icon) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        c.setPadding(dp(6), dp(6), dp(6), dp(6));
        c.setBackground(glassGradient(
                Color.rgb(12, 18, 18),
                Color.rgb(22, 70, 51),
                Color.rgb(65, 185, 118),
                dp(12)
        ));
        c.addView(tv(icon, 21, Color.WHITE, Typeface.BOLD));
        c.addView(tv(value, 24, Color.rgb(255, 178, 64), Typeface.BOLD));
        c.addView(tv(title, 11, Color.rgb(220, 230, 224), Typeface.BOLD));
        if (android.os.Build.VERSION.SDK_INT >= 21) c.setElevation(dp(4));
        return c;
    }






    private void header(String active) {
        LinearLayout board = new LinearLayout(this);
        board.setOrientation(LinearLayout.VERTICAL);
        board.setPadding(dp(12), dp(10), dp(12), dp(10));
        board.setBackground(glassGradient(
                Color.rgb(13, 19, 19),
                Color.rgb(18, 66, 48),
                Color.rgb(255, 155, 48),
                dp(14)
        ));
        if (android.os.Build.VERSION.SDK_INT >= 21) board.setElevation(dp(10));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tag = tv("DERBY\nTV", 13, Color.rgb(10, 12, 12), Typeface.BOLD);
        tag.setBackground(bg(Color.rgb(255, 155, 48), dp(10), Color.WHITE, 1));
        titleRow.addView(tag, new LinearLayout.LayoutParams(dp(70), dp(58)));

        LinearLayout title = new LinearLayout(this);
        title.setOrientation(LinearLayout.VERTICAL);
        TextView a = tv("ديربي كفردريان", 24, Color.WHITE, Typeface.BOLD);
        a.setGravity(Gravity.RIGHT);
        TextView b = tv("Broadcast Match Center", 12, Color.rgb(220, 235, 225), Typeface.BOLD);
        b.setGravity(Gravity.RIGHT);
        title.addView(a);
        title.addView(b);
        titleRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

        board.addView(titleRow);
        root.addView(board);

        DerbyStats ds = derbyStats();
        LinearLayout liveScore = new LinearLayout(this);
        liveScore.setOrientation(LinearLayout.HORIZONTAL);
        liveScore.setGravity(Gravity.CENTER);
        liveScore.setPadding(0, dp(10), 0, 0);

        liveScore.addView(scoreMiniTeam(teamA, ds.wA + " فوز"), new LinearLayout.LayoutParams(0, dp(92), 1));

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setGravity(Gravity.CENTER);
        mid.setBackground(bg(Color.rgb(8, 10, 13), dp(10), Color.rgb(255,155,48), 2));
        mid.addView(tv(ds.gA + " : " + ds.gB, 25, Color.rgb(255,155,48), Typeface.BOLD));
        mid.addView(tv(ds.played + " مباراة", 11, Color.LTGRAY, Typeface.BOLD));
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0, dp(92), .85f);
        mp.setMargins(dp(8), 0, dp(8), 0);
        liveScore.addView(mid, mp);

        liveScore.addView(scoreMiniTeam(teamB, ds.wB + " فوز"), new LinearLayout.LayoutParams(0, dp(92), 1));
        board.addView(liveScore);

        String[] tabs;
        if (role == 1) tabs = new String[]{"الرئيسية","الفريق1","الفريق2","لاعب","الموعد","نتيجة","الديربي","خروج"};
        else if (role == 2) tabs = new String[]{"الرئيسية","فريقي","لاعب","خصوصية","خروج"};
        else tabs = new String[]{"الرئيسية","الفريقين","الديربي","هدافين","جدول","مدير"};

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setPadding(0, dp(9), 0, dp(6));
        hsv.addView(nav);

        for (String s: tabs) {
            Button button = btn(iconForTab(s) + " " + (s.equals(active) ? s + " ●" : s));
            if (s.equals(active)) {
                button.setTextColor(Color.WHITE);
                button.setBackground(bg(Color.rgb(21, 90, 62), dp(14), Color.rgb(255,155,48), 2));
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(108), dp(50));
            lp.setMargins(dp(3), 0, dp(3), 0);
            nav.addView(button, lp);

            if (s.equals("الرئيسية")) button.setOnClickListener(v -> { if (role==1) showAdminHome(); else if (role==2) showTeam2Home(); else showHome(); });
            if (s.equals("الفريقين")) button.setOnClickListener(v -> showTeamsPage());
            if (s.equals("الديربي")) button.setOnClickListener(v -> showDerbyPage());
            if (s.equals("هدافين")) button.setOnClickListener(v -> showLeadersPage());
            if (s.equals("جدول")) button.setOnClickListener(v -> showSchedule(false));
            if (s.equals("مدير")) button.setOnClickListener(v -> showManagerGate());
            if (s.equals("الفريق1")) button.setOnClickListener(v -> showTeamPage(teamA, true, true));
            if (s.equals("الفريق2") || s.equals("فريقي")) button.setOnClickListener(v -> showTeamPage(teamB, false, true));
            if (s.equals("لاعب")) button.setOnClickListener(v -> showPlayerManager(role==1 ? teamA : teamB));
            if (s.equals("خصوصية")) button.setOnClickListener(v -> showPrivacyTeam2());
            if (s.equals("الموعد")) button.setOnClickListener(v -> showNextEditor());
            if (s.equals("نتيجة")) button.setOnClickListener(v -> showAddResult());
            if (s.equals("خروج")) button.setOnClickListener(v -> showLanding());
        }
        root.addView(hsv);
    }



    private LinearLayout scoreMini(String icon, String name, String stat) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        c.setBackground(bg(Color.rgb(11, 18, 18), dp(10), Color.rgb(65,185,118), 1));
        c.addView(tv(icon, 22, Color.WHITE, Typeface.BOLD));
        c.addView(tv(name, 14, Color.WHITE, Typeface.BOLD));
        c.addView(tv(stat, 11, Color.rgb(255,155,48), Typeface.BOLD));
        return c;
    }



    private LinearLayout scoreMiniTeam(Team t, String stat) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        c.setBackground(bg(Color.rgb(11, 18, 18), dp(10), Color.rgb(65,185,118), 1));
        c.addView(teamLogoView(t, 42), new LinearLayout.LayoutParams(dp(42), dp(42)));
        c.addView(tv(t.name, 13, Color.WHITE, Typeface.BOLD));
        c.addView(tv(stat, 11, Color.rgb(255,155,48), Typeface.BOLD));
        return c;
    }

    private String iconForTab(String s) {
        if (s.contains("رئيس")) return "🏠";
        if (s.contains("فريق")) return "👥";
        if (s.contains("لاعب")) return "⭐";
        if (s.contains("موعد") || s.contains("جدول")) return "📅";
        if (s.contains("نتيجة")) return "➕";
        if (s.contains("ديربي")) return "🏆";
        if (s.contains("هداف")) return "🥇";
        if (s.contains("مدير") || s.contains("خصوصية")) return "🔐";
        if (s.contains("خروج")) return "↩️";
        return "⚽";
    }





    private LinearLayout teamScoreHeader(Team t, int wins) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        c.setPadding(dp(5), dp(5), dp(5), dp(5));
        c.setBackground(bg(Color.rgb(11, 18, 18), dp(10), Color.rgb(65,185,118), 1));
        c.addView(teamLogoView(t, 46), new LinearLayout.LayoutParams(dp(46), dp(46)));
        c.addView(tv(t.name, 13, Color.WHITE, Typeface.BOLD));
        c.addView(tv(wins + " فوز", 11, GOLD, Typeface.BOLD));
        return c;
    }





    private Button squareTile(String icon, String title, String sub) {
        Button b = btn(icon + "\n" + title + "\n" + sub);
        b.setTextSize(12);
        b.setGravity(Gravity.CENTER);
        b.setTextColor(Color.WHITE);
        b.setBackground(glassGradient(
                Color.rgb(13, 23, 22),
                Color.rgb(22, 78, 55),
                Color.rgb(255, 155, 48),
                dp(12)
        ));
        return b;
    }




    private LinearLayout matchRowCard(String title, String center, String right) {
        return matchRowCard(title, center, right, "•");
    }

    private LinearLayout matchRowCard(String title, String center, String right, String icon) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), dp(7), dp(8), dp(7));
        row.setBackground(bg(Color.rgb(10, 16, 16), dp(10), Color.rgb(65,185,118), 1));
        row.addView(tv(icon, 22, Color.WHITE, Typeface.BOLD), new LinearLayout.LayoutParams(dp(45), dp(45)));

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        TextView a = tv(title, 13, Color.WHITE, Typeface.BOLD); a.setGravity(Gravity.RIGHT);
        TextView b = tv(center, 12, Color.rgb(220,235,225), Typeface.BOLD); b.setGravity(Gravity.RIGHT);
        info.addView(a); info.addView(b);
        row.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(tv(right, 13, Color.rgb(255,155,48), Typeface.BOLD), new LinearLayout.LayoutParams(dp(82), -2));
        return row;
    }




    private LinearLayout teamDisplayCard(Team t, boolean first) {
        LinearLayout c = card();
        c.setBackground(glassGradient(
                first ? Color.rgb(15, 44, 35) : Color.rgb(45, 35, 22),
                first ? Color.rgb(18, 86, 60) : Color.rgb(91, 60, 30),
                first ? Color.rgb(65, 185, 118) : Color.rgb(255, 155, 48),
                dp(14)
        ));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(teamLogoView(t, 86), new LinearLayout.LayoutParams(dp(86), dp(86)));

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        TextView name = tv(t.name, 23, Color.WHITE, Typeface.BOLD); name.setGravity(Gravity.RIGHT);
        TextView sub = tv("الخطة " + t.formation + "  |  " + t.players.size() + " لاعب", 13, Color.rgb(225,235,225), Typeface.BOLD); sub.setGravity(Gravity.RIGHT);
        info.addView(name);
        info.addView(sub);
        top.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
        c.addView(top);

        Player scorer = topPlayer("goals", t);
        Player assist = topPlayer("assists", t);
        c.addView(matchRowCard("الهداف", scorer == null ? "-" : scorer.name, scorer == null ? "0" : scorer.goals + " هدف", "🥇"));
        c.addView(matchRowCard("الأكثر صناعة", assist == null ? "-" : assist.name, assist == null ? "0" : assist.assists + " صناعة", "🎯"));

        Button open = btn("فتح صفحة الفريق");
        open.setOnClickListener(v -> showTeamPage(t, first, role == 1 || (role == 2 && !first)));
        c.addView(open, new LinearLayout.LayoutParams(-1, dp(54)));
        return c;
    }




    private LinearLayout planShowcase(Team t, boolean hidden, boolean first) {
        LinearLayout c = card();
        c.setBackground(glassGradient(
                Color.rgb(10, 18, 18),
                Color.rgb(17, 70, 50),
                Color.rgb(65, 185, 118),
                dp(14)
        ));
        c.addView(tv("TACTICAL LINEUP", 11, Color.rgb(255,155,48), Typeface.BOLD));
        c.addView(tv(t.name + " • " + t.formation, 20, Color.WHITE, Typeface.BOLD));
        if (hidden && role == 0) {
            c.addView(hiddenCard(t.name));
        } else {
            TacticsView view = new TacticsView(this);
            view.setTeam(t);
            c.addView(view, new LinearLayout.LayoutParams(-1, dp(700)));
        }
        Button open = btn("عرض صفحة الفريق");
        open.setOnClickListener(v -> showTeamPage(t, first, role == 1 || (role == 2 && !first)));
        c.addView(open, new LinearLayout.LayoutParams(-1, dp(54)));
        return c;
    }



    private void showHome() {
        role = 0;
        loadLocal();
        base();
        header("الرئيسية");

        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, 0, 0, dp(26));
        sv.addView(box);

        box.addView(nextMatchCard(false));

        box.addView(section("لوحة العرض الرئيسية"));
        LinearLayout gridA = new LinearLayout(this);
        gridA.setOrientation(LinearLayout.HORIZONTAL);
        Button teams = squareTile("👥", "الفريقين", "اللاعبين والخطط");
        Button derby = squareTile("🏆", "الديربي", "الترتيب العام");
        teams.setOnClickListener(v -> showTeamsPage());
        derby.setOnClickListener(v -> showDerbyPage());
        gridA.addView(teams, new LinearLayout.LayoutParams(0, dp(118), 1));
        gridA.addView(derby, new LinearLayout.LayoutParams(0, dp(118), 1));
        box.addView(gridA);

        LinearLayout gridB = new LinearLayout(this);
        gridB.setOrientation(LinearLayout.HORIZONTAL);
        Button leaders = squareTile("🥇", "الهدافين", "صناع اللعب");
        Button schedule = squareTile("📅", "الجدول", "النتائج والخطط");
        leaders.setOnClickListener(v -> showLeadersPage());
        schedule.setOnClickListener(v -> showSchedule(false));
        gridB.addView(leaders, new LinearLayout.LayoutParams(0, dp(118), 1));
        gridB.addView(schedule, new LinearLayout.LayoutParams(0, dp(118), 1));
        box.addView(gridB);

        box.addView(section("عرض الفريقين"));
        LinearLayout teamsRow = new LinearLayout(this);
        teamsRow.setOrientation(LinearLayout.HORIZONTAL);
        teamsRow.addView(teamDisplayCard(teamA, true), new LinearLayout.LayoutParams(0, -2, 1));
        teamsRow.addView(teamDisplayCard(teamB, false), new LinearLayout.LayoutParams(0, -2, 1));
        box.addView(teamsRow);

        box.addView(section("الخطط والتكتيك"));
        box.addView(planShowcase(teamA, hideA, true));
        box.addView(planShowcase(teamB, hideB, false));

        box.addView(section("إحصائيات سريعة"));
        DerbyStats ds = derbyStats();
        LinearLayout s1 = new LinearLayout(this);
        s1.setOrientation(LinearLayout.HORIZONTAL);
        s1.addView(tinyStat("مباريات", ""+ds.played, "📅"), new LinearLayout.LayoutParams(0, dp(92), 1));
        s1.addView(tinyStat("الأهداف", ""+(ds.gA+ds.gB), "🥅"), new LinearLayout.LayoutParams(0, dp(92), 1));
        s1.addView(tinyStat("التعادل", ""+ds.draw, "🤝"), new LinearLayout.LayoutParams(0, dp(92), 1));
        box.addView(s1);

        box.addView(section("آخر النتائج"));
        String h = sp.getString("history", "").trim();
        if (h.isEmpty()) box.addView(emptyCard("لا توجد نتائج مسجلة بعد"));
        else {
            String[] rows = h.split("\\n");
            for (int i=0; i<Math.min(3, rows.length); i++) {
                Match m = parseMatch(rows[i]);
                if (m != null) box.addView(matchCard(m));
            }
        }

        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
    }





    private LinearLayout nextMatchCard(boolean admin) {
        LinearLayout c = card();
        c.setBackground(glassGradient(
                Color.rgb(12, 18, 18),
                Color.rgb(23, 88, 60),
                Color.rgb(255, 155, 48),
                dp(14)
        ));
        c.addView(tv("MATCHDAY", 12, Color.rgb(255,155,48), Typeface.BOLD));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);

        row.addView(scoreMiniTeam(teamA, "HOME"), new LinearLayout.LayoutParams(0, dp(100), 1));
        TextView center = tv("VS", 28, Color.rgb(255,155,48), Typeface.BOLD);
        center.setBackground(bg(Color.rgb(8,10,13), dp(10), Color.WHITE, 1));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(dp(82), dp(100));
        cp.setMargins(dp(8), 0, dp(8), 0);
        row.addView(center, cp);
        row.addView(scoreMiniTeam(teamB, "AWAY"), new LinearLayout.LayoutParams(0, dp(100), 1));
        c.addView(row);

        String line = nextDate.isEmpty() ? "لم يحدد بعد" : nextDate;
        if (!nextTime.isEmpty()) line += "  •  " + nextTime;
        if (!nextPlace.isEmpty()) line += "  •  " + nextPlace;
        c.addView(tv(line, 15, Color.WHITE, Typeface.BOLD));
        if (!nextNote.isEmpty()) c.addView(tv("ملاحظة: " + nextNote, 13, Color.rgb(220,235,225), Typeface.BOLD));

        if (admin) {
            Button b = btn("تعديل موعد المباراة");
            b.setOnClickListener(v -> showNextEditor());
            c.addView(b, new LinearLayout.LayoutParams(-1, dp(56)));
        }
        return c;
    }




    private LinearLayout leaderStrip() {
        LinearLayout c = card();
        Player topG = topPlayer("goals", null), topA = topPlayer("assists", null), topR = topPlayer("rating", null);
        c.addView(trophyRow("🥇 الهداف", topG==null?"-":topG.name, topG==null?"0":topG.goals+" هدف"));
        c.addView(trophyRow("🎯 صانع اللعب", topA==null?"-":topA.name, topA==null?"0":topA.assists+" صناعة"));
        c.addView(trophyRow("🌟 أعلى تقييم", topR==null?"-":topR.name, topR==null?"0":String.valueOf(topR.rating)));
        return c;
    }

    private LinearLayout trophyRow(String title, String name, String stat) {
        LinearLayout r = new LinearLayout(this); r.setOrientation(LinearLayout.HORIZONTAL); r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(6), dp(6), dp(6), dp(6));
        r.setBackground(bg(Color.rgb(8, 20, 45), dp(14), Color.rgb(45,75,120), 1));
        r.addView(tv(title, 13, CYAN, Typeface.BOLD), new LinearLayout.LayoutParams(0, -2, 1.2f));
        r.addView(tv(name, 15, Color.WHITE, Typeface.BOLD), new LinearLayout.LayoutParams(0, -2, 1.3f));
        r.addView(tv(stat, 14, GOLD, Typeface.BOLD), new LinearLayout.LayoutParams(0, -2, .9f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.setMargins(0,dp(3),0,dp(3)); r.setLayoutParams(lp);
        return r;
    }

    private LinearLayout emptyCard(String msg) { LinearLayout c = card(); c.addView(tv(msg, 16, Color.LTGRAY, Typeface.BOLD)); return c; }


    private void showTeamsPage() {
        role = 0;
        loadLocal();
        base();
        header("الفريقين");

        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0,0,0,dp(26));
        sv.addView(box);

        box.addView(section("بطاقات الفرق"));
        box.addView(teamDisplayCard(teamA, true));
        box.addView(teamDisplayCard(teamB, false));

        box.addView(section("مقارنة سريعة"));
        DerbyStats ds = derbyStats();
        LinearLayout c = card();
        c.addView(matchRowCard(teamA.name, "فوز: " + ds.wA + " • أهداف: " + ds.gA, teamA.icon, "🟦"));
        c.addView(matchRowCard(teamB.name, "فوز: " + ds.wB + " • أهداف: " + ds.gB, teamB.icon, "⬛"));
        c.addView(matchRowCard("التعادل", ds.draw + " مباريات", "🤝", "📊"));
        box.addView(c);

        box.addView(section("خطط الفريقين"));
        box.addView(planShowcase(teamA, hideA, true));
        box.addView(planShowcase(teamB, hideB, false));

        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
    }



    private LinearLayout teamOverviewCard(Team t, boolean admin) {
        LinearLayout c = teamDisplayCard(t, t == teamA);
        if (admin) {
            Button add = btn("➕ إضافة لاعب");
            add.setOnClickListener(v -> showPlayerEditor(t, null));
            c.addView(add, new LinearLayout.LayoutParams(-1, dp(54)));
        }
        return c;
    }


    private void showTeamPage(Team t, boolean first, boolean admin) {
        if (role==2 && first) { showTeam2Home(); return; }
        loadLocal(); base(); header(first ? "الفريق1" : (role==2 ? "فريقي" : "الفريق2"));
        ScrollView sv = new ScrollView(this); LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); sv.addView(box);
        box.addView(teamOverviewCard(t, admin));
        box.addView(section("📋 التشكيلة الحالية"));
        boolean hidden = first ? hideA : hideB;
        if (!admin && hidden) box.addView(hiddenCard(t.name)); else { TacticsView view = new TacticsView(this); view.setTeam(t); box.addView(view, new LinearLayout.LayoutParams(-1, dp(690))); }
        box.addView(section("👥 قائمة اللاعبين"));
        for (Player p : t.players) box.addView(playerRow(p, t, admin));
        if (admin) {
            Button logo = btn("إضافة / تغيير شعار الفريق");
            logo.setOnClickListener(v -> chooseTeamLogo(t, first));
            box.addView(logo, new LinearLayout.LayoutParams(-1, dp(58)));

            Button editTeam = btn("⚙️ تعديل الفريق والتشكيلة"); editTeam.setOnClickListener(v -> showTeamEditor(first)); box.addView(editTeam, new LinearLayout.LayoutParams(-1, dp(58)));
            Button add = btn("➕ إضافة لاعب جديد"); add.setOnClickListener(v -> showPlayerEditor(t, null)); box.addView(add, new LinearLayout.LayoutParams(-1, dp(58)));
        }
        root.addView(sv, new LinearLayout.LayoutParams(-1,0,1));
    }

    private LinearLayout playerRow(Player p, Team t, boolean admin) {
        LinearLayout c = card();
        LinearLayout r = new LinearLayout(this); r.setOrientation(LinearLayout.HORIZONTAL); r.setGravity(Gravity.CENTER_VERTICAL);
        ImageView avatar = playerAvatar(p, 76);
        r.addView(avatar, new LinearLayout.LayoutParams(dp(76), dp(76)));
        LinearLayout info = new LinearLayout(this); info.setOrientation(LinearLayout.VERTICAL);
        info.addView(tv("#" + p.number + "  " + p.name, 17, Color.WHITE, Typeface.BOLD));
        info.addView(tv(p.position + " • " + p.age + " سنة • تقييم " + p.rating, 13, Color.LTGRAY, Typeface.BOLD));
        r.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
        c.addView(r);
        LinearLayout st = new LinearLayout(this); st.setOrientation(LinearLayout.HORIZONTAL);
        st.addView(tinyStat("أهداف", ""+p.goals, "🥅"), new LinearLayout.LayoutParams(0, dp(78), 1));
        st.addView(tinyStat("صناعة", ""+p.assists, "🎯"), new LinearLayout.LayoutParams(0, dp(78), 1));
        st.addView(tinyStat("مباريات", ""+p.matches, "🏟️"), new LinearLayout.LayoutParams(0, dp(78), 1));
        c.addView(st);
        Button profile = btn(admin ? "فتح / تعديل الملف الشخصي" : "الملف الشخصي"); profile.setOnClickListener(v -> showPlayerProfile(t, p, admin)); c.addView(profile, new LinearLayout.LayoutParams(-1, dp(52)));
        return c;
    }

    private int positionColor(String pos) {
        if (pos.contains("حارس")) return Color.rgb(246, 199, 75);
        if (pos.contains("دفاع") || pos.contains("مدافع")) return Color.rgb(70, 195, 255);
        if (pos.contains("وسط") || pos.contains("محور")) return Color.rgb(35, 194, 107);
        if (pos.contains("هجوم") || pos.contains("مهاجم")) return Color.rgb(235, 65, 74);
        return Color.rgb(130, 105, 255);
    }
    private String positionIcon(String pos) {
        if (pos.contains("حارس")) return "🧤";
        if (pos.contains("دفاع") || pos.contains("مدافع")) return "🛡️";
        if (pos.contains("وسط") || pos.contains("محور")) return "⚙️";
        if (pos.contains("هجوم") || pos.contains("مهاجم")) return "⚡";
        return "⭐";
    }

    private void showPlayerProfile(Team team, Player p, boolean admin) {
        base(); header(role==2 ? "لاعب" : (role==1 ? "لاعب" : "هدافين"));
        ScrollView sv = new ScrollView(this); LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); sv.addView(box);
        LinearLayout c = card(); c.setGravity(Gravity.CENTER);
        c.addView(playerAvatar(p, 138), new LinearLayout.LayoutParams(dp(138), dp(138)));
        c.addView(tv("#" + p.number + "  " + p.name, 27, Color.WHITE, Typeface.BOLD));
        c.addView(tv(team.name + " • " + p.position, 15, CYAN, Typeface.BOLD));
        c.addView(tv("العمر: " + p.age + " • القدم: " + p.foot + " • التقييم: " + p.rating, 14, Color.LTGRAY, Typeface.BOLD));
        box.addView(c);
        LinearLayout grid1 = new LinearLayout(this); grid1.setOrientation(LinearLayout.HORIZONTAL);
        grid1.addView(tinyStat("أهداف", ""+p.goals, "🥅"), new LinearLayout.LayoutParams(0, dp(92), 1));
        grid1.addView(tinyStat("صناعة", ""+p.assists, "🎯"), new LinearLayout.LayoutParams(0, dp(92), 1));
        grid1.addView(tinyStat("مباريات", ""+p.matches, "🏟️"), new LinearLayout.LayoutParams(0, dp(92), 1));
        box.addView(grid1);
        LinearLayout grid2 = new LinearLayout(this); grid2.setOrientation(LinearLayout.HORIZONTAL);
        grid2.addView(tinyStat("أصفر", ""+p.yellow, "🟨"), new LinearLayout.LayoutParams(0, dp(92), 1));
        grid2.addView(tinyStat("أحمر", ""+p.red, "🟥"), new LinearLayout.LayoutParams(0, dp(92), 1));
        grid2.addView(tinyStat("رقم", ""+p.number, "#"), new LinearLayout.LayoutParams(0, dp(92), 1));
        box.addView(grid2);
        LinearLayout notes = card(); notes.addView(tv("ملاحظات اللاعب", 18, GOLD, Typeface.BOLD)); notes.addView(tv(p.notes == null || p.notes.isEmpty() ? "لا توجد ملاحظات" : p.notes, 15, Color.WHITE, Typeface.BOLD)); box.addView(notes);
        if (admin) {
            box.addView(tv("الصورة المختارة ستظهر مباشرة داخل خطة التشكيلة على الملعب", 13, MINT, Typeface.BOLD));
            Button photo = btn("📸 تغيير الصورة الشخصية");
            photo.setOnClickListener(v -> choosePlayerPhoto(team, p));
            box.addView(photo, new LinearLayout.LayoutParams(-1, dp(58)));

            Button edit = btn("✏️ تعديل بيانات اللاعب"); edit.setOnClickListener(v -> showPlayerEditor(team, p)); box.addView(edit, new LinearLayout.LayoutParams(-1, dp(58)));
            Button stats = btn("⚡ تعديل أرقام اللاعب بسرعة"); stats.setOnClickListener(v -> showQuickStatsEditor(team, p)); box.addView(stats, new LinearLayout.LayoutParams(-1, dp(58)));
        }
        root.addView(sv, new LinearLayout.LayoutParams(-1,0,1));
    }

    private void showPlayerEditor(Team team, Player old) {
        boolean isNew = old == null; Player p = isNew ? new Player("", team.players.size()+1, "وسط", 18) : old;
        base(); header("لاعب");
        ScrollView sv = new ScrollView(this); LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); sv.addView(box);
        box.addView(section(isNew ? "إضافة لاعب جديد" : "تعديل الملف الشخصي"));
        if (!isNew) {
            LinearLayout photoCard = card();
            photoCard.setGravity(Gravity.CENTER);
            photoCard.addView(playerAvatar(p, 110), new LinearLayout.LayoutParams(dp(110), dp(110)));
            Button choose = btn("📸 اختيار صورة شخصية");
            choose.setOnClickListener(v -> choosePlayerPhoto(team, p));
            photoCard.addView(choose, new LinearLayout.LayoutParams(-1, dp(56)));
            box.addView(photoCard);
        }
        EditText name = input(p.name), number = input(String.valueOf(p.number)), pos = input(p.position), age = input(String.valueOf(p.age)), foot = input(p.foot), rating = input(String.valueOf(p.rating)), goals = input(String.valueOf(p.goals)), assists = input(String.valueOf(p.assists)), matches = input(String.valueOf(p.matches)), yellow = input(String.valueOf(p.yellow)), red = input(String.valueOf(p.red)), notes = input(p.notes);
        number.setInputType(InputType.TYPE_CLASS_NUMBER); age.setInputType(InputType.TYPE_CLASS_NUMBER); rating.setInputType(InputType.TYPE_CLASS_NUMBER); goals.setInputType(InputType.TYPE_CLASS_NUMBER); assists.setInputType(InputType.TYPE_CLASS_NUMBER); matches.setInputType(InputType.TYPE_CLASS_NUMBER); yellow.setInputType(InputType.TYPE_CLASS_NUMBER); red.setInputType(InputType.TYPE_CLASS_NUMBER);
        addField(box, "اسم اللاعب", name); addField(box, "رقم اللاعب", number); addField(box, "المركز", pos); addField(box, "العمر", age); addField(box, "القدم", foot); addField(box, "التقييم من 100", rating); addField(box, "الأهداف", goals); addField(box, "الصناعات", assists); addField(box, "المباريات", matches); addField(box, "بطاقات صفراء", yellow); addField(box, "بطاقات حمراء", red); addField(box, "ملاحظات", notes);
        Button save = btn("حفظ اللاعب");
        save.setOnClickListener(v -> { p.name=clean(name.getText().toString(),"لاعب جديد"); p.number=parse(number.getText().toString()); p.position=clean(pos.getText().toString(),"وسط"); p.age=parse(age.getText().toString()); p.foot=clean(foot.getText().toString(),"يمين"); p.rating=parse(rating.getText().toString()); p.goals=parse(goals.getText().toString()); p.assists=parse(assists.getText().toString()); p.matches=parse(matches.getText().toString()); p.yellow=parse(yellow.getText().toString()); p.red=parse(red.getText().toString()); p.notes=clean(notes.getText().toString(),""); if(isNew) team.players.add(p); saveAllAndSync(); hideKeyboard(); showTeamPage(team, team==teamA, true); });
        box.addView(save, new LinearLayout.LayoutParams(-1, dp(58)));
        if (!isNew) { Button del = btn("🗑️ حذف اللاعب"); del.setOnClickListener(v -> { team.players.remove(p); for(int i=0;i<8;i++) if(team.lineup[i].equals(p.id)) team.lineup[i]=""; saveAllAndSync(); showTeamPage(team, team==teamA, true); }); box.addView(del, new LinearLayout.LayoutParams(-1, dp(58))); }
        root.addView(sv, new LinearLayout.LayoutParams(-1,0,1));
    }

    private void showQuickStatsEditor(Team team, Player p) {
        base(); header("لاعب"); LinearLayout c = card(); c.addView(tv("تعديل سريع: " + p.name, 22, Color.WHITE, Typeface.BOLD));
        Button goal=btn("➕ هدف"), assist=btn("➕ صناعة"), match=btn("➕ مباراة"), minusG=btn("➖ هدف");
        goal.setOnClickListener(v -> { p.goals++; saveAllAndSync(); showPlayerProfile(team,p,true); });
        assist.setOnClickListener(v -> { p.assists++; saveAllAndSync(); showPlayerProfile(team,p,true); });
        match.setOnClickListener(v -> { p.matches++; saveAllAndSync(); showPlayerProfile(team,p,true); });
        minusG.setOnClickListener(v -> { if(p.goals>0) p.goals--; saveAllAndSync(); showPlayerProfile(team,p,true); });
        c.addView(goal, new LinearLayout.LayoutParams(-1, dp(58))); c.addView(assist, new LinearLayout.LayoutParams(-1, dp(58))); c.addView(match, new LinearLayout.LayoutParams(-1, dp(58))); c.addView(minusG, new LinearLayout.LayoutParams(-1, dp(58))); root.addView(c);
    }

    private void addField(LinearLayout box, String title, EditText e) { box.addView(label(title)); box.addView(e, new LinearLayout.LayoutParams(-1, dp(55))); }

    private void showTeamEditor(boolean first) {
        if(role==2 && first){ showTeam2Home(); return; }
        Team team = first ? teamA : teamB;
        base(); header(first ? "الفريق1" : (role==2 ? "فريقي" : "الفريق2"));
        ScrollView sv=new ScrollView(this); LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); sv.addView(box);
        box.addView(section("إعدادات الفريق والتشكيلة"));
        LinearLayout logoCard = card();
        logoCard.setGravity(Gravity.CENTER);
        logoCard.addView(teamLogoView(team, 118), new LinearLayout.LayoutParams(dp(118), dp(118)));
        logoCard.addView(tv("شعار الفريق", 18, GOLD, Typeface.BOLD));
        Button logoBtn = btn("إضافة / تغيير شعار الفريق");
        logoBtn.setOnClickListener(v -> chooseTeamLogo(team, first));
        logoCard.addView(logoBtn, new LinearLayout.LayoutParams(-1, dp(56)));
        box.addView(logoCard);

        EditText name=input(team.name), icon=input(team.icon); addField(box,"اسم الفريق",name); addField(box,"رمز احتياطي للفريق",icon);
        box.addView(label("الخطة")); Spinner form=new Spinner(this); String[] forms={"3-3-1","3-2-2","2-3-2","1-3-3","خطة يدوية"}; ArrayAdapter<String> ad=new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, forms); form.setAdapter(ad); for(int i=0;i<forms.length;i++) if(forms[i].equals(team.formation)) form.setSelection(i); box.addView(form, new LinearLayout.LayoutParams(-1,dp(55)));
        Spinner[] pick=new Spinner[8]; for(int i=0;i<8;i++){ box.addView(label("لاعب التشكيلة رقم " + (i+1))); pick[i]=playerSpinner(team,team.lineup[i]); box.addView(pick[i], new LinearLayout.LayoutParams(-1,dp(55))); }
        CheckBox hide=new CheckBox(this); hide.setText(first?"إخفاء تشكيلة الفريق الأول عن العرض":"إخفاء تشكيلة الفريق الثاني عن العرض"); hide.setTextColor(Color.WHITE); hide.setTextSize(15); hide.setGravity(Gravity.RIGHT); hide.setChecked(first?hideA:hideB); box.addView(hide, new LinearLayout.LayoutParams(-1,dp(60)));
        Button save=btn("حفظ الفريق"); save.setOnClickListener(v -> { team.name=clean(name.getText().toString(),team.name); team.icon=clean(icon.getText().toString(),team.icon); team.formation=form.getSelectedItem().toString(); for(int i=0;i<8;i++){ Player sel=(Player)pick[i].getSelectedItem(); team.lineup[i]=sel==null?"":sel.id; } if(first) hideA=hide.isChecked(); else hideB=hide.isChecked(); saveAllAndSync(); hideKeyboard(); showTeamPage(team, first, true); }); box.addView(save, new LinearLayout.LayoutParams(-1,dp(58)));
        Button manual=btn("🎯 رسم الخطة بالسحب"); manual.setOnClickListener(v -> { team.formation="خطة يدوية"; saveAllAndSync(); showManualPlan(team, first); }); box.addView(manual, new LinearLayout.LayoutParams(-1,dp(58)));
        root.addView(sv, new LinearLayout.LayoutParams(-1,0,1));
    }

    private Spinner playerSpinner(Team team, String selectedId) {
        Spinner spn = new Spinner(this); ArrayAdapter<Player> ad = new ArrayAdapter<Player>(this, android.R.layout.simple_spinner_dropdown_item, team.players); spn.setAdapter(ad); for(int i=0;i<team.players.size();i++) if(team.players.get(i).id.equals(selectedId)) spn.setSelection(i); return spn;
    }

    private void showManualPlan(Team team, boolean first) {
        base(); header(first?"الفريق1":"الفريق2"); root.addView(tv("اسحب اللاعبين داخل الملعب ثم اضغط حفظ", 15, Color.WHITE, Typeface.BOLD));
        ManualTacticsView editor=new ManualTacticsView(this); editor.setTeam(team); root.addView(editor, new LinearLayout.LayoutParams(-1,0,1));
        Button save=btn("حفظ الخطة اليدوية"); save.setOnClickListener(v -> { team.formation="خطة يدوية"; saveAllAndSync(); showTeamPage(team, first, true); }); root.addView(save, new LinearLayout.LayoutParams(-1,dp(58)));
    }


    private void showPlayerManager(Team team) {
        if (team == null) team = teamB;
        showTeamPage(team, team == teamA, true);
    }

    private void showAdminHome() {
        role=1; loadLocal(); base(); header("الرئيسية");
        ScrollView sv=new ScrollView(this); LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); sv.addView(box);
        box.addView(nextMatchCard(true)); box.addView(section("لوحة الإدارة"));
        LinearLayout g1=new LinearLayout(this); g1.setOrientation(LinearLayout.HORIZONTAL);
        Button t1=btn("🟦 فريق 1"), t2=btn("⬛ فريق 2"); t1.setOnClickListener(v -> showTeamPage(teamA,true,true)); t2.setOnClickListener(v -> showTeamPage(teamB,false,true)); g1.addView(t1,new LinearLayout.LayoutParams(0,dp(60),1)); g1.addView(t2,new LinearLayout.LayoutParams(0,dp(60),1)); box.addView(g1);
        Button res=btn("➕ تسجيل نتيجة"); res.setOnClickListener(v -> showAddResult()); box.addView(res,new LinearLayout.LayoutParams(-1,dp(60)));
        Button derby=btn("🏆 صفحة الديربي والإحصائيات"); derby.setOnClickListener(v -> showDerbyPage()); box.addView(derby,new LinearLayout.LayoutParams(-1,dp(60)));
        root.addView(sv, new LinearLayout.LayoutParams(-1,0,1));
    }

    private void showTeam2Home() {
        role=2; loadLocal(); base(); header("الرئيسية");
        ScrollView sv=new ScrollView(this); LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); sv.addView(box);
        box.addView(teamOverviewCard(teamB,true)); box.addView(section("التشكيلة")); TacticsView view=new TacticsView(this); view.setTeam(teamB); box.addView(view,new LinearLayout.LayoutParams(-1,dp(610))); root.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
    }



    private void showManagerGate() {
        role = 0;
        base();
        Space s = new Space(this);
        root.addView(s, new LinearLayout.LayoutParams(1, dp(24)));

        LinearLayout c = card();
        c.setGravity(Gravity.CENTER);
        c.setPadding(dp(18), dp(24), dp(18), dp(24));
        c.setBackground(glassGradient(
                Color.rgb(14, 20, 20),
                Color.rgb(24, 82, 60),
                Color.rgb(255, 155, 48),
                dp(16)
        ));

        TextView shield = tv("MANAGER\nROOM", 15, Color.rgb(10,12,12), Typeface.BOLD);
        shield.setBackground(bg(Color.rgb(255,155,48), dp(12), Color.WHITE, 1));
        c.addView(shield, new LinearLayout.LayoutParams(dp(115), dp(78)));

        c.addView(tv("لوحة الإدارة", 31, Color.WHITE, Typeface.BOLD));
        c.addView(tv("إدارة الفرق، اللاعبين، الصور، الخطط والنتائج", 14, Color.rgb(220,235,225), Typeface.BOLD));

        Button main = btn("دخول المدير الرئيسي");
        Button team2 = btn("دخول مدير الفريق الثاني");
        Button back = btn("رجوع للتطبيق");
        main.setOnClickListener(v -> showPin(1));
        team2.setOnClickListener(v -> showPin(2));
        back.setOnClickListener(v -> showLanding());

        c.addView(main, new LinearLayout.LayoutParams(-1, dp(62)));
        c.addView(team2, new LinearLayout.LayoutParams(-1, dp(62)));
        c.addView(back, new LinearLayout.LayoutParams(-1, dp(56)));
        root.addView(c);
    }



    private void showPin(int target) {
        base(); LinearLayout c=card(); c.setGravity(Gravity.CENTER); c.addView(tv(target==1?"👑 المدير الرئيسي":"🛡️ مدير الفريق الثاني",26,Color.WHITE,Typeface.BOLD));
        EditText pin=input(""); pin.setHint("رمز الدخول"); pin.setGravity(Gravity.CENTER); pin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        Button enter=btn("دخول"); enter.setOnClickListener(v -> { String code=pin.getText().toString().trim(); if(target==1&&MAIN_PIN.equals(code)){role=1; hideKeyboard(); showAdminHome();} else if(target==2&&TEAM2_PIN.equals(code)){role=2; hideKeyboard(); showTeam2Home();} else Toast.makeText(this,"رمز الدخول غير صحيح",Toast.LENGTH_SHORT).show(); });
        Button back=btn("رجوع"); back.setOnClickListener(v -> showManagerGate()); c.addView(pin,new LinearLayout.LayoutParams(-1,dp(58))); c.addView(enter,new LinearLayout.LayoutParams(-1,dp(58))); c.addView(back,new LinearLayout.LayoutParams(-1,dp(55))); root.addView(c);
    }

    private void showNextEditor() {
        role=1; base(); header("الموعد"); LinearLayout c=card();
        EditText date=input(nextDate.isEmpty()?new SimpleDateFormat("yyyy/MM/dd",Locale.US).format(new Date()):nextDate), time=input(nextTime.isEmpty()?"20:00":nextTime), place=input(nextPlace), note=input(nextNote);
        addField(c,"التاريخ",date); addField(c,"الوقت",time); addField(c,"الملعب",place); addField(c,"ملاحظة",note);
        Button save=btn("حفظ الموعد"); save.setOnClickListener(v -> { nextDate=clean(date.getText().toString(),""); nextTime=clean(time.getText().toString(),""); nextPlace=clean(place.getText().toString(),""); nextNote=clean(note.getText().toString(),""); saveAllAndSync(); showAdminHome(); }); c.addView(save,new LinearLayout.LayoutParams(-1,dp(58))); root.addView(c);
    }

    private void showAddResult() {
        role=1; base(); header("نتيجة"); ScrollView sv=new ScrollView(this); LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); sv.addView(box); box.addView(section("تسجيل نتيجة الديربي"));
        EditText date=input(new SimpleDateFormat("yyyy/MM/dd",Locale.US).format(new Date())), ga=input("0"), gb=input("0"); ga.setInputType(InputType.TYPE_CLASS_NUMBER); gb.setInputType(InputType.TYPE_CLASS_NUMBER);
        addField(box,"التاريخ",date); addField(box,"أهداف "+teamA.name,ga); addField(box,"أهداف "+teamB.name,gb);
        Button save=btn("حفظ النتيجة"); save.setOnClickListener(v -> { int a=parse(ga.getText().toString()), b=parse(gb.getText().toString()); String rec=serializeMatch(date.getText().toString(),a,b,hideA,hideB); String old=sp.getString("history",""); sp.edit().putString("history",rec+"\n"+old).apply(); saveAllAndSync(); showSchedule(true); }); box.addView(save,new LinearLayout.LayoutParams(-1,dp(58))); root.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
    }

    private void showPrivacyTeam2() {
        role=2; base(); header("خصوصية"); LinearLayout c=card(); c.addView(tv("خصوصية الفريق الثاني",22,Color.WHITE,Typeface.BOLD)); CheckBox cb=new CheckBox(this); cb.setText("إخفاء التشكيلة عن العرض"); cb.setTextColor(Color.WHITE); cb.setTextSize(16); cb.setGravity(Gravity.RIGHT); cb.setChecked(hideB); c.addView(cb,new LinearLayout.LayoutParams(-1,dp(64))); Button save=btn("حفظ الخصوصية"); save.setOnClickListener(v -> { hideB=cb.isChecked(); saveAllAndSync(); showTeam2Home(); }); c.addView(save,new LinearLayout.LayoutParams(-1,dp(58))); root.addView(c);
    }

    private void showSchedule(boolean admin) {
        loadLocal(); base(); header("جدول"); ScrollView sv=new ScrollView(this); LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); sv.addView(box); box.addView(section("المباراة القادمة")); box.addView(nextMatchCard(admin&&role==1)); box.addView(section("سجل المباريات")); String h=sp.getString("history","").trim(); if(h.isEmpty()) box.addView(emptyCard("لا توجد مباريات")); else for(String r:h.split("\\n")){ Match m=parseMatch(r); if(m!=null) box.addView(matchCard(m)); } root.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
    }

    private LinearLayout matchCard(Match m, boolean admin) {
        return matchCard(m);
    }

    private LinearLayout matchCard(Match m) {
        LinearLayout c=card(); c.addView(tv("MATCH RESULT",12,CYAN,Typeface.BOLD)); c.addView(tv(m.date,13,Color.LTGRAY,Typeface.BOLD)); c.addView(tv(teamA.name+"   "+m.ga+" - "+m.gb+"   "+teamB.name,21,Color.WHITE,Typeface.BOLD)); String res=m.ga==m.gb?"تعادل":(m.ga>m.gb?"فوز "+teamA.name:"فوز "+teamB.name); c.addView(tv(res,15,GOLD,Typeface.BOLD)); return c;
    }

    private void showDerbyPage() {
        loadLocal(); base(); header("الديربي"); ScrollView sv=new ScrollView(this); LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); sv.addView(box); DerbyStats s=derbyStats(); box.addView(section("🏆 ترتيب الديربي")); box.addView(standings()); box.addView(section("📊 إحصائيات الديربي")); LinearLayout g1=new LinearLayout(this); g1.setOrientation(LinearLayout.HORIZONTAL); g1.addView(tinyStat("مباريات",""+s.played,"📅"),new LinearLayout.LayoutParams(0,dp(92),1)); g1.addView(tinyStat("أهداف",""+(s.gA+s.gB),"🥅"),new LinearLayout.LayoutParams(0,dp(92),1)); g1.addView(tinyStat("معدل",s.played==0?"0":String.format(Locale.US,"%.1f",(s.gA+s.gB)/(double)s.played),"⚡"),new LinearLayout.LayoutParams(0,dp(92),1)); box.addView(g1); box.addView(section("🥇 نجوم الديربي")); box.addView(leaderStrip()); root.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
    }

    private LinearLayout standings() { DerbyStats s=derbyStats(); LinearLayout c=card(); c.addView(tableRow("الفريق","لعب","فوز","تعادل","خسارة","نقاط",true)); int pA=s.wA*3+s.draw,pB=s.wB*3+s.draw; c.addView(tableRow(teamA.name,""+s.played,""+s.wA,""+s.draw,""+s.wB,""+pA,false)); c.addView(tableRow(teamB.name,""+s.played,""+s.wB,""+s.draw,""+s.wA,""+pB,false)); c.addView(tv("الأهداف: "+teamA.name+" "+s.gA+" / "+teamB.name+" "+s.gB,14,Color.LTGRAY,Typeface.BOLD)); return c; }
    private LinearLayout tableRow(String a,String b,String c,String d,String e,String f,boolean head){ LinearLayout r=new LinearLayout(this); r.setOrientation(LinearLayout.HORIZONTAL); r.setGravity(Gravity.CENTER); r.setPadding(dp(3),dp(5),dp(3),dp(5)); r.setBackground(bg(head?Color.rgb(18,47,88):Color.rgb(8,20,45),dp(12),Color.rgb(45,75,120),1)); r.addView(tv(a,12,head?GOLD:Color.WHITE,Typeface.BOLD),new LinearLayout.LayoutParams(0,-2,1.6f)); r.addView(tv(b,12,Color.WHITE,Typeface.BOLD),new LinearLayout.LayoutParams(0,-2,.7f)); r.addView(tv(c,12,Color.WHITE,Typeface.BOLD),new LinearLayout.LayoutParams(0,-2,.7f)); r.addView(tv(d,12,Color.WHITE,Typeface.BOLD),new LinearLayout.LayoutParams(0,-2,.8f)); r.addView(tv(e,12,Color.WHITE,Typeface.BOLD),new LinearLayout.LayoutParams(0,-2,.7f)); r.addView(tv(f,12,head?GOLD:Color.WHITE,Typeface.BOLD),new LinearLayout.LayoutParams(0,-2,.8f)); LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.setMargins(0,dp(3),0,dp(3)); r.setLayoutParams(lp); return r; }

    private void showLeadersPage() { loadLocal(); base(); header("هدافين"); ScrollView sv=new ScrollView(this); LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); sv.addView(box); box.addView(section("🥅 هدافو الديربي")); addLeaderboard(box,"goals"); box.addView(section("🎯 صناع الديربي")); addLeaderboard(box,"assists"); box.addView(section("🌟 الأعلى تقييمًا")); addLeaderboard(box,"rating"); root.addView(sv,new LinearLayout.LayoutParams(-1,0,1)); }
    private void addLeaderboard(LinearLayout box,String type){ ArrayList<Player> all=allPlayers(); Collections.sort(all,(a,b)->valueOf(b,type)-valueOf(a,type)); int n=Math.min(10,all.size()); for(int i=0;i<n;i++){ Player p=all.get(i); LinearLayout c=card(); c.addView(trophyRow((i+1)+". "+positionIcon(p.position),p.name,valueOf(p,type)+(type.equals("assists")?" صناعة":type.equals("goals")?" هدف":" تقييم"))); box.addView(c); } }
    private Player topPlayer(String type,Team team){ ArrayList<Player> list=team==null?allPlayers():team.players; Player best=null; for(Player p:list) if(best==null||valueOf(p,type)>valueOf(best,type)) best=p; return best; }
    private int valueOf(Player p,String type){ if(type.equals("assists")) return p.assists; if(type.equals("rating")) return p.rating; if(type.equals("matches")) return p.matches; return p.goals; }
    private ArrayList<Player> allPlayers(){ ArrayList<Player> all=new ArrayList<>(); all.addAll(teamA.players); all.addAll(teamB.players); return all; }
    private LinearLayout hiddenCard(String team){ LinearLayout c=card(); c.setBackground(bg(Color.rgb(55,20,28),dp(20),RED,1)); c.addView(tv(team,20,Color.WHITE,Typeface.BOLD)); c.addView(tv("التشكيلة مخفية",15,Color.LTGRAY,Typeface.BOLD)); return c; }

    private DerbyStats derbyStats(){ DerbyStats s=new DerbyStats(); String h=sp.getString("history","").trim(); if(h.isEmpty()) return s; for(String r:h.split("\\n")){ Match m=parseMatch(r); if(m==null) continue; s.played++; s.gA+=m.ga; s.gB+=m.gb; if(m.ga>m.gb) s.wA++; else if(m.gb>m.ga) s.wB++; else s.draw++; } return s; }

    private void loadLocal() {
        String state=sp.getString("state_json","");
        if(!state.isEmpty()) {
            try {
                applyState(new JSONObject(state));
                restorePhotoCache();
                return;
            } catch(Exception ignored) {}
        }
        // migrate old minimal fields if existed
        nextDate=sp.getString("next_date", nextDate);
        nextTime=sp.getString("next_time", nextTime);
        nextPlace=sp.getString("next_place", nextPlace);
        nextNote=sp.getString("next_note", nextNote);
        restorePhotoCache();
    }


    private void saveAllAndSync(){
        restorePhotoCache();
        cachePhotosFromPlayers();
        try{ sp.edit().putString("state_json",buildState().toString()).apply(); }catch(Exception ignored){}
        pushFirebase();
    }

    private boolean firebaseEnabled(){ return FIREBASE_DB_URL.startsWith("https://"); }
    private String firebaseUrl(){ String u=FIREBASE_DB_URL; while(u.endsWith("/")) u=u.substring(0,u.length()-1); return u+"/derby_kafrdrian/state.json"; }

    private void pullFirebase(final Runnable after){
        if(!firebaseEnabled()){after.run(); return;}
        new Thread(() -> {
            try{
                String res=http("GET",firebaseUrl(),null);
                if(res!=null&&res.trim().length()>0&&!"null".equals(res.trim())){
                    JSONObject o=new JSONObject(res);
                    applyState(o);
                    restorePhotoCache();
                    cachePhotosFromPlayers();
                    sp.edit()
                            .putString("state_json",buildState().toString())
                            .putString("history",o.optString("history",sp.getString("history","")))
                            .apply();
                }
            }catch(Exception ignored){}
            runOnUiThread(after);
        }).start();
    }

    private void pushFirebase(){ if(!firebaseEnabled()) return; new Thread(() -> { try{ http("PUT",firebaseUrl(),buildState().toString()); }catch(Exception ignored){} }).start(); }

    private JSONObject buildState() throws Exception { JSONObject o=new JSONObject(); o.put("teamA",teamToJson(teamA)); o.put("teamB",teamToJson(teamB)); o.put("nextDate",nextDate); o.put("nextTime",nextTime); o.put("nextPlace",nextPlace); o.put("nextNote",nextNote); o.put("hideA",hideA); o.put("hideB",hideB); o.put("history",sp.getString("history","")); o.put("updatedAt",System.currentTimeMillis()); return o; }
    private JSONObject teamToJson(Team t) throws Exception { JSONObject o=new JSONObject(); o.put("id",t.id); o.put("name",t.name); o.put("icon",t.icon); o.put("logoBase64",t.logoBase64); o.put("formation",t.formation); JSONArray players=new JSONArray(); for(Player p:t.players) players.put(playerToJson(p)); JSONArray line=new JSONArray(); for(int i=0;i<8;i++) line.put(t.lineup[i]); JSONArray xs=new JSONArray(), ys=new JSONArray(); for(int i=0;i<8;i++){ xs.put((double)t.x[i]); ys.put((double)t.y[i]); } o.put("players",players); o.put("lineup",line); o.put("x",xs); o.put("y",ys); return o; }
    private JSONObject playerToJson(Player p) throws Exception { JSONObject o=new JSONObject(); o.put("id",p.id); o.put("name",p.name); o.put("number",p.number); o.put("position",p.position); o.put("age",p.age); o.put("foot",p.foot); o.put("goals",p.goals); o.put("assists",p.assists); o.put("matches",p.matches); o.put("yellow",p.yellow); o.put("red",p.red); o.put("rating",p.rating); o.put("notes",p.notes); o.put("photoBase64",p.photoBase64); return o; }
    private void applyState(JSONObject o) throws Exception { if(o.has("teamA")) teamA=teamFromJson(o.getJSONObject("teamA"),teamA); if(o.has("teamB")) teamB=teamFromJson(o.getJSONObject("teamB"),teamB); nextDate=o.optString("nextDate",nextDate); nextTime=o.optString("nextTime",nextTime); nextPlace=o.optString("nextPlace",nextPlace); nextNote=o.optString("nextNote",nextNote); hideA=o.optBoolean("hideA",o.optBoolean("hideTeamAForUsers",hideA)); hideB=o.optBoolean("hideB",o.optBoolean("hideTeamBForUsers",hideB)); }
    private Team teamFromJson(JSONObject o,Team fallback) throws Exception { Team t=new Team(o.optString("name",fallback.name),o.optString("icon",fallback.icon)); t.id=o.optString("id",fallback.id); t.logoBase64=o.optString("logoBase64", o.optString("logo", fallback.logoBase64)); t.formation=o.optString("formation",fallback.formation); t.players.clear(); JSONArray ps=o.optJSONArray("players"); if(ps!=null&&ps.length()>0){ for(int i=0;i<ps.length();i++){ Object item=ps.get(i); if(item instanceof JSONObject) t.players.add(playerFromJson((JSONObject)item)); else t.players.add(new Player(String.valueOf(item),i+1,i==0?"حارس":"لاعب",18)); } } else t.players.addAll(fallback.players); JSONArray line=o.optJSONArray("lineup"); if(line!=null) for(int i=0;i<Math.min(8,line.length());i++) t.lineup[i]=line.optString(i,""); else for(int i=0;i<Math.min(8,t.players.size());i++) t.lineup[i]=t.players.get(i).id; JSONArray xs=o.optJSONArray("x"), ys=o.optJSONArray("y"); if(xs!=null&&ys!=null) for(int i=0;i<8;i++){ t.x[i]=(float)xs.optDouble(i,t.x[i]); t.y[i]=(float)ys.optDouble(i,t.y[i]); } return t; }
    private Player playerFromJson(JSONObject o){ Player p=new Player(o.optString("name","لاعب"),o.optInt("number",1),o.optString("position","وسط"),o.optInt("age",18)); p.id=o.optString("id",p.id); p.foot=o.optString("foot","يمين"); p.goals=o.optInt("goals",0); p.assists=o.optInt("assists",0); p.matches=o.optInt("matches",0); p.yellow=o.optInt("yellow",0); p.red=o.optInt("red",0); p.rating=o.optInt("rating",70); p.notes=o.optString("notes",""); p.photoBase64=o.optString("photoBase64", o.optString("photo", "")); return p; }
    private String http(String method,String urlText,String body) throws Exception { HttpURLConnection c=(HttpURLConnection)new URL(urlText).openConnection(); c.setRequestMethod(method); c.setConnectTimeout(9000); c.setReadTimeout(9000); c.setRequestProperty("Content-Type","application/json; charset=utf-8"); if(body!=null){ c.setDoOutput(true); OutputStream os=c.getOutputStream(); os.write(body.getBytes("UTF-8")); os.close(); } BufferedReader br=new BufferedReader(new InputStreamReader(c.getResponseCode()>=400?c.getErrorStream():c.getInputStream(),"UTF-8")); StringBuilder sb=new StringBuilder(); String line; while((line=br.readLine())!=null) sb.append(line); br.close(); c.disconnect(); return sb.toString(); }

    private String serializeMatch(String date,int ga,int gb,boolean ha,boolean hb){ return safe(date)+"§"+ga+"§"+gb+"§"+ha+"§"+hb; }
    private Match parseMatch(String row){ try{ String[] p=row.split("§"); if(p.length<3) return null; Match m=new Match(); m.date=p[0]; m.ga=Integer.parseInt(p[1]); m.gb=Integer.parseInt(p[2]); if(p.length>4){ m.hideA="true".equals(p[3]); m.hideB="true".equals(p[4]); } return m; }catch(Exception e){ return null; } }
    private String safe(String s){ return s==null?"":s.replace("§"," ").replace("\n"," "); }
    private String clean(String s,String fallback){ if(s==null) return fallback; s=s.trim(); return s.isEmpty()?fallback:s; }
    private int parse(String s){ try{return Integer.parseInt(s.trim());}catch(Exception e){return 0;} }
    private int dp(int v){ return (int)(v*getResources().getDisplayMetrics().density+.5f); }
    private void hideKeyboard(){ try{ InputMethodManager imm=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE); View v=getCurrentFocus(); if(imm!=null&&v!=null) imm.hideSoftInputFromWindow(v.getWindowToken(),0);}catch(Exception ignored){} }

    static class DerbyStats { int played,wA,wB,draw,gA,gB; }
    static class Match { String date; int ga,gb; boolean hideA,hideB; }
    static class Team { String id=UUID.randomUUID().toString(), name, icon, logoBase64="", formation="3-3-1"; ArrayList<Player> players=new ArrayList<>(); String[] lineup=new String[]{"","","","","","","",""}; float[] x=new float[8], y=new float[8]; Team(String name,String icon){ this.name=name; this.icon=icon; float[][] f=TacticsView.getFormation(formation); for(int i=0;i<8;i++){x[i]=f[i][0]; y[i]=f[i][1];} } Player get(String id){ for(Player p:players) if(p.id.equals(id)) return p; return players.size()>0?players.get(0):null; } }
    static class Player { String id=UUID.randomUUID().toString(), name, position, foot="يمين", notes="", photoBase64=""; int number, age, goals=0, assists=0, matches=0, yellow=0, red=0, rating=70; Player(String name,int number,String position,int age){ this.name=name; this.number=number; this.position=position; this.age=age; } public String toString(){ return "#"+number+" "+name+" - "+position; } }

    public static class ManualTacticsView extends TacticsView { int active=-1; public ManualTacticsView(Context c){ super(c); } @Override public boolean onTouchEvent(android.view.MotionEvent e){ if(team==null||pitch==null) return true; if(e.getAction()==android.view.MotionEvent.ACTION_DOWN){ active=nearest(e.getX(),e.getY()); return true; } if(e.getAction()==android.view.MotionEvent.ACTION_MOVE&&active>=0){ team.x[active]=Math.max(.06f,Math.min(.94f,(e.getX()-pitch.left)/pitch.width())); team.y[active]=Math.max(.06f,Math.min(.94f,(e.getY()-pitch.top)/pitch.height())); invalidate(); return true; } if(e.getAction()==android.view.MotionEvent.ACTION_UP||e.getAction()==android.view.MotionEvent.ACTION_CANCEL){ active=-1; return true; } return true; } private int nearest(float x,float y){ int best=0; double bd=999999; for(int i=0;i<8;i++){ float px=pitch.left+pitch.width()*team.x[i], py=pitch.top+pitch.height()*team.y[i]; double d=Math.hypot(x-px,y-py); if(d<bd){bd=d; best=i;}} return best; } }
    public static class TacticsView extends View { protected Team team; protected RectF pitch; protected Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); public TacticsView(Context c){ super(c); setLayerType(View.LAYER_TYPE_SOFTWARE,null); } public void setTeam(Team t){ team=t; } @Override protected void onDraw(Canvas c){ if(team==null) return; int w=getWidth(), h=getHeight(); p.setStyle(Paint.Style.FILL); p.setColor(Color.rgb(5,11,31)); c.drawRect(0,0,w,h,p); pitch=new RectF(w*.07f,h*.08f,w*.93f,h*.94f); drawPitch(c,pitch); p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextSize(h*.035f); p.setColor(Color.WHITE); c.drawText(team.name,w/2f,h*.055f,p); float[][] f="خطة يدوية".equals(team.formation)?null:getFormation(team.formation); for(int i=0;i<8;i++){ float xx=f==null?team.x[i]:f[i][0], yy=f==null?team.y[i]:f[i][1]; Player pl=team.get(team.lineup[i]); drawPlayer(c,pitch.left+pitch.width()*xx,pitch.top+pitch.height()*yy,i+1,pl); } }
        private void drawPitch(Canvas c,RectF r){
            RectF outer=new RectF(r.left-28,r.top-28,r.right+28,r.bottom+24);
            p.setStyle(Paint.Style.FILL);
            LinearGradient stadium = new LinearGradient(outer.left, outer.top, outer.right, outer.bottom,
                    Color.rgb(12,18,18), Color.rgb(30,90,63), Shader.TileMode.CLAMP);
            p.setShader(stadium);
            c.drawRoundRect(outer,18,18,p);
            p.setShader(null);

            p.setStyle(Paint.Style.FILL);
            LinearGradient turf = new LinearGradient(r.left, r.top, r.right, r.bottom,
                    Color.rgb(20, 120, 72), Color.rgb(5, 74, 50), Shader.TileMode.CLAMP);
            p.setShader(turf);
            c.drawRoundRect(r,14,14,p);
            p.setShader(null);

            int rows=14;
            for(int i=0;i<rows;i++){
                p.setColor(i%2==0?Color.argb(40,255,255,255):Color.argb(25,0,0,0));
                c.drawRect(r.left,r.top+i*r.height()/rows,r.right,r.top+(i+1)*r.height()/rows,p);
            }

            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(4,r.width()*.006f));
            p.setColor(Color.WHITE);
            c.drawRoundRect(r,14,14,p);
            p.setStrokeWidth(Math.max(2,r.width()*.004f));
            p.setColor(Color.rgb(255,155,48));
            c.drawRoundRect(new RectF(r.left+8,r.top+8,r.right-8,r.bottom-8),10,10,p);

            p.setColor(Color.WHITE);
            p.setStrokeWidth(Math.max(3,r.width()*.004f));
            c.drawLine(r.left,r.centerY(),r.right,r.centerY(),p);
            c.drawCircle(r.centerX(),r.centerY(),r.width()*.12f,p);
            float bw=r.width()*.36f,bh=r.height()*.12f;
            c.drawRect(r.centerX()-bw/2,r.top,r.centerX()+bw/2,r.top+bh,p);
            c.drawRect(r.centerX()-bw/2,r.bottom-bh,r.centerX()+bw/2,r.bottom,p);

            p.setStyle(Paint.Style.FILL);
        }

        public static float[][] getFormation(String f){ if("3-2-2".equals(f)) return new float[][]{{.50f,.91f},{.22f,.74f},{.50f,.74f},{.78f,.74f},{.35f,.54f},{.65f,.54f},{.38f,.30f},{.62f,.30f}}; if("2-3-2".equals(f)) return new float[][]{{.50f,.91f},{.32f,.74f},{.68f,.74f},{.26f,.55f},{.50f,.55f},{.74f,.55f},{.38f,.30f},{.62f,.30f}}; if("1-3-3".equals(f)) return new float[][]{{.50f,.91f},{.50f,.74f},{.25f,.54f},{.50f,.54f},{.75f,.54f},{.27f,.30f},{.50f,.30f},{.73f,.30f}}; return new float[][]{{.50f,.91f},{.22f,.74f},{.50f,.74f},{.78f,.74f},{.30f,.50f},{.50f,.58f},{.70f,.50f},{.50f,.28f}}; }
        private void drawPlayer(Canvas c,float x,float y,int n,Player player){
            String name = player == null ? ("لاعب " + n) : player.name;
            String pos = player == null ? "لاعب" : player.position;
            float rad = 36;
            Bitmap photo = photoBitmap(player, (int)(rad*2));
            if (photo != null) {
                RectF oval = new RectF(x-rad, y-rad, x+rad, y+rad);
                c.drawBitmap(photo, null, oval, p);
            } else {
                p.setShader(new RadialGradient(x-rad/3,y-rad/3,rad*1.5f,Color.rgb(70,195,255),Color.rgb(12,48,128),Shader.TileMode.CLAMP));
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(x,y,rad,p);
                p.setShader(null);
                p.setColor(Color.WHITE);
                p.setTextAlign(Paint.Align.CENTER);
                p.setTypeface(Typeface.DEFAULT_BOLD);
                p.setTextSize(19);
                c.drawText(String.valueOf(player == null ? n : player.number),x,y+7,p);
            }

            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(4);
            p.setColor(Color.WHITE);
            c.drawCircle(x,y,rad,p);
            p.setStrokeWidth(2);
            p.setColor(Color.rgb(246,199,75));
            c.drawCircle(x,y,rad+4,p);

            RectF card=new RectF(x-76,y+44,x+76,y+86);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.rgb(6,14,34));
            c.drawRoundRect(card,11,11,p);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(Color.rgb(246,199,75));
            p.setStrokeWidth(2);
            c.drawRoundRect(card,11,11,p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.WHITE);
            p.setTextSize(13);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            c.drawText(name,x,y+64,p);
            p.setColor(Color.rgb(190,210,235));
            p.setTextSize(10);
            c.drawText(pos,x,y+79,p);
        }

        private Bitmap photoBitmap(Player player, int size) {
            try {
                if (player == null || player.photoBase64 == null || player.photoBase64.length() < 50) return null;
                byte[] bytes = Base64.decode(player.photoBase64, Base64.DEFAULT);
                Bitmap src = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (src == null) return null;
                int side = Math.min(src.getWidth(), src.getHeight());
                Bitmap crop = Bitmap.createBitmap(src, (src.getWidth()-side)/2, (src.getHeight()-side)/2, side, side);
                Bitmap scaled = Bitmap.createScaledBitmap(crop, size, size, true);
                Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
                Canvas cc = new Canvas(out);
                Paint pp = new Paint(Paint.ANTI_ALIAS_FLAG);
                cc.drawCircle(size/2f, size/2f, size/2f, pp);
                pp.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
                cc.drawBitmap(scaled, 0, 0, pp);
                pp.setXfermode(null);
                return out;
            } catch(Exception e) {
                return null;
            }
        }
    }
}
