package id.sayid.app;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class MainActivity extends android.app.Activity implements SensorEventListener {
    private static final int REQ_LOCATION = 10;
    private static final int REQ_AUDIO = 11;
    private final int green = Color.rgb(15, 107, 79);
    private LinearLayout root;
    private FrameLayout content;
    private TextView title;
    private SharedPreferences prefs;
    private Location currentLocation;
    private PrayerSchedule currentSchedule;
    private CompassView compassView;
    private SensorManager sensorManager;
    private final float[] gravity = new float[3];
    private final float[] geomagnetic = new float[3];
    private boolean hasGravity = false;
    private boolean hasGeomagnetic = false;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("sayid_settings", MODE_PRIVATE);
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        buildShell();
        requestNeededPermissions();
        showSchedulePage();
        updateLocation();
    }

    private void buildShell() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        title = new TextView(this);
        title.setText("Sayid");
        title.setTextColor(Color.WHITE);
        title.setTextSize(22);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setPadding(dp(20), dp(18), dp(20), dp(18));
        title.setBackgroundColor(green);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout nav = new LinearLayout(this);
        nav.setGravity(Gravity.CENTER);
        nav.setBackgroundColor(Color.rgb(246, 248, 247));
        String[] labels = {"Jadwal", "Kiblat", "Setting", "About"};
        View.OnClickListener[] actions = {v -> showSchedulePage(), v -> showCompassPage(), v -> showSettingsPage(), v -> showAboutPage()};
        for (int i = 0; i < labels.length; i++) {
            Button b = new Button(this);
            b.setText(labels[i]);
            b.setAllCaps(false);
            b.setOnClickListener(actions[i]);
            nav.addView(b, new LinearLayout.LayoutParams(0, dp(56), 1));
        }
        root.addView(nav, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
    }

    private void requestNeededPermissions() {
        List<String> permissions = new ArrayList<>();
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) permissions.add(Manifest.permission.ACCESS_FINE_LOCATION);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) permissions.add(Manifest.permission.POST_NOTIFICATIONS);
        if (!permissions.isEmpty()) requestPermissions(permissions.toArray(new String[0]), REQ_LOCATION);
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        updateLocation();
    }

    private void setContent(String pageTitle, View view) {
        title.setText(pageTitle);
        content.removeAllViews();
        content.addView(view, new FrameLayout.LayoutParams(-1, -1));
    }

    private ScrollView scroll(LinearLayout child) {
        ScrollView s = new ScrollView(this);
        s.addView(child);
        return s;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(18), dp(18), dp(18), dp(18));
        return l;
    }

    private TextView text(String value, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setPadding(0, dp(6), 0, dp(6));
        return t;
    }

    private void showSchedulePage() {
        LinearLayout l = column();
        l.addView(text("Jadwal sholat hari ini", 24, green));
        TextView status = text("Mengambil lokasi GPS dan data Kemenag RI...", 16, Color.DKGRAY);
        l.addView(status);
        Button refresh = new Button(this);
        refresh.setText("Refresh lokasi & jadwal");
        refresh.setAllCaps(false);
        refresh.setOnClickListener(v -> { status.setText("Memperbarui..."); updateLocation(); });
        l.addView(refresh);
        if (currentSchedule != null) fillSchedule(l, currentSchedule); else l.addView(text("Izinkan lokasi agar Sayid bisa mencari wilayah jadwal terdekat. Fallback: Jakarta Pusat.", 15, Color.GRAY));
        setContent("Sayid • Jadwal", scroll(l));
    }

    private void fillSchedule(LinearLayout l, PrayerSchedule s) {
        l.addView(text(s.locationName + " • " + s.dateLabel, 17, Color.DKGRAY));
        l.addView(text("Sumber: jadwal resmi Kementerian Agama RI via MyQuran API", 13, Color.GRAY));
        String[][] rows = {{"Imsak", s.imsak}, {"Subuh", s.subuh}, {"Dzuhur", s.dzuhur}, {"Ashar", s.ashar}, {"Maghrib", s.maghrib}, {"Isya", s.isya}};
        for (String[] row : rows) {
            TextView item = text(row[0] + "     " + row[1], 22, Color.rgb(32, 48, 43));
            item.setBackgroundColor(Color.rgb(241, 247, 244));
            item.setPadding(dp(16), dp(12), dp(16), dp(12));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
            p.setMargins(0, dp(6), 0, dp(6));
            l.addView(item, p);
        }
        Button alarms = new Button(this);
        alarms.setText("Aktifkan alarm untuk jadwal hari ini");
        alarms.setAllCaps(false);
        alarms.setOnClickListener(v -> scheduleAlarms(s));
        l.addView(alarms);
    }

    private void showCompassPage() {
        LinearLayout l = column();
        l.addView(text("Kompas kiblat", 24, green));
        String loc = currentLocation == null ? "Menunggu GPS..." : String.format(Locale.US, "Lokasi: %.5f, %.5f", currentLocation.getLatitude(), currentLocation.getLongitude());
        l.addView(text(loc, 15, Color.DKGRAY));
        compassView = new CompassView(this);
        l.addView(compassView, new LinearLayout.LayoutParams(-1, dp(360)));
        l.addView(text("Jarum hijau mengarah ke Ka'bah dari posisi GPS Anda. Putar ponsel membentuk angka 8 jika kompas belum stabil.", 14, Color.GRAY));
        setContent("Sayid • Kiblat", l);
        registerCompass();
    }

    private void showSettingsPage() {
        LinearLayout l = column();
        l.addView(text("Pengaturan pengingat", 24, green));
        CheckBox adzan = new CheckBox(this);
        adzan.setText("Putar adzan saat waktu sholat tiba");
        adzan.setTextSize(17);
        adzan.setChecked(prefs.getBoolean("adzan_enabled", true));
        adzan.setOnCheckedChangeListener((buttonView, isChecked) -> prefs.edit().putBoolean("adzan_enabled", isChecked).apply());
        l.addView(adzan);
        CheckBox vibrate = new CheckBox(this);
        vibrate.setText("Getarkan perangkat");
        vibrate.setTextSize(17);
        vibrate.setChecked(prefs.getBoolean("vibrate_enabled", true));
        vibrate.setOnCheckedChangeListener((buttonView, isChecked) -> prefs.edit().putBoolean("vibrate_enabled", isChecked).apply());
        l.addView(vibrate);
        l.addView(text("Suara adzan", 19, green));
        String selected = prefs.getString("manual_adzan_uri", "");
        l.addView(text(TextUtils.isEmpty(selected) ? "Saat ini memakai suara notifikasi perangkat. Tambahkan MP3 adzan berlisensi bebas dari file Anda." : "Manual MP3 dipilih: " + selected, 14, Color.DKGRAY));
        Button pick = new Button(this);
        pick.setText("Pilih file MP3 adzan manual");
        pick.setAllCaps(false);
        pick.setOnClickListener(v -> pickAdzanFile());
        l.addView(pick);
        Button clear = new Button(this);
        clear.setText("Kembali ke suara notifikasi perangkat");
        clear.setAllCaps(false);
        clear.setOnClickListener(v -> { prefs.edit().remove("manual_adzan_uri").apply(); showSettingsPage(); });
        l.addView(clear);
        l.addView(text("Catatan: Sayid belum membundel audio adzan agar aman dari lisensi. Jika Anda punya rekaman gratis/izin pakai, pilih lewat tombol MP3.", 14, Color.GRAY));
        setContent("Sayid • Setting", scroll(l));
    }

    private void showAboutPage() {
        LinearLayout l = column();
        l.addView(text("Tentang Sayid", 24, green));
        l.addView(text("Saya membangun Sayid untuk mengenang ayah saya, yang selalu menelepon dan mengingatkan ketika sudah waktunya sholat.", 17, Color.DKGRAY));
        l.addView(text("Semoga aplikasi kecil ini menjadi pengingat lembut untuk menjaga sholat tepat waktu dan menjadi amal jariyah untuk keluarga.", 16, Color.DKGRAY));
        l.addView(text("Donasi masjid", 21, green));
        l.addView(text("Masjid yang ayah bantu bangun sejak saya masih SD akan ditampilkan di sini. Nomor rekening donasi akan ditambahkan setelah tersedia.", 16, Color.DKGRAY));
        Button donate = new Button(this);
        donate.setText("Nomor rekening segera hadir");
        donate.setEnabled(false);
        l.addView(donate);
        setContent("Sayid • About", scroll(l));
    }

    private void pickAdzanFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("audio/mpeg");
        startActivityForResult(intent, REQ_AUDIO);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_AUDIO && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            prefs.edit().putString("manual_adzan_uri", uri.toString()).apply();
            showSettingsPage();
        }
    }

    private void updateLocation() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            fetchScheduleForArea("Jakarta Pusat");
            return;
        }
        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        Location last = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
        if (last == null) last = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
        if (last != null) onLocationFound(last);
        try {
            lm.requestSingleUpdate(LocationManager.NETWORK_PROVIDER, new LocationListener() {
                @Override public void onLocationChanged(Location location) { onLocationFound(location); }
                @Override public void onProviderEnabled(String provider) {}
                @Override public void onProviderDisabled(String provider) {}
                @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
            }, null);
        } catch (Exception ignored) { fetchScheduleForArea("Jakarta Pusat"); }
    }

    private void onLocationFound(Location location) {
        currentLocation = location;
        String area = reverseArea(location);
        fetchScheduleForArea(area == null ? "Jakarta Pusat" : area);
        if (compassView != null) compassView.invalidate();
    }

    private String reverseArea(Location location) {
        try {
            List<Address> addresses = new Geocoder(this, new Locale("id", "ID")).getFromLocation(location.getLatitude(), location.getLongitude(), 1);
            if (addresses != null && !addresses.isEmpty()) {
                Address a = addresses.get(0);
                if (a.getSubAdminArea() != null) return a.getSubAdminArea();
                if (a.getLocality() != null) return a.getLocality();
                if (a.getAdminArea() != null) return a.getAdminArea();
            }
        } catch (Exception ignored) {}
        return null;
    }

    private void fetchScheduleForArea(String area) {
        new Thread(() -> {
            try {
                City city = findKemenagCity(area);
                String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
                String json = httpGet("https://api.myquran.com/v2/sholat/jadwal/" + city.id + "/" + today);
                JSONObject data = new JSONObject(json).getJSONObject("data");
                JSONObject jadwal = data.getJSONObject("jadwal");
                PrayerSchedule s = new PrayerSchedule();
                s.locationName = data.optString("lokasi", city.name);
                s.dateLabel = jadwal.optString("tanggal", today);
                s.imsak = jadwal.optString("imsak");
                s.subuh = jadwal.optString("subuh");
                s.dzuhur = jadwal.optString("dzuhur");
                s.ashar = jadwal.optString("ashar");
                s.maghrib = jadwal.optString("maghrib");
                s.isya = jadwal.optString("isya");
                currentSchedule = s;
                runOnUiThread(this::showSchedulePage);
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Gagal mengambil jadwal: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private City findKemenagCity(String area) throws Exception {
        String json = httpGet("https://api.myquran.com/v2/sholat/kota/semua");
        JSONArray arr = new JSONObject(json).getJSONArray("data");
        String cleaned = normalize(area);
        City fallback = new City("1301", "KOTA JAKARTA");
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            String name = o.optString("lokasi");
            String id = o.optString("id");
            String n = normalize(name);
            if (n.contains(cleaned) || cleaned.contains(n.replace("KOTA ", "").replace("KAB. ", ""))) return new City(id, name);
            if (n.contains("JAKARTA PUSAT")) fallback = new City(id, name);
        }
        return fallback;
    }

    private String normalize(String s) {
        if (s == null) return "";
        return s.toUpperCase(Locale.US).replace("KABUPATEN", "KAB.").replace("ADMINISTRASI", "").replace("CITY", "").trim();
    }

    private String httpGet(String spec) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(spec).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(10000);
        c.setRequestProperty("User-Agent", "Sayid/0.1 Android");
        BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream()));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) sb.append(line);
        r.close();
        return sb.toString();
    }

    private void scheduleAlarms(PrayerSchedule s) {
        String[][] rows = {{"Subuh", s.subuh}, {"Dzuhur", s.dzuhur}, {"Ashar", s.ashar}, {"Maghrib", s.maghrib}, {"Isya", s.isya}};
        for (String[] row : rows) scheduleAlarm(row[0], row[1]);
        Toast.makeText(this, "Alarm jadwal hari ini diaktifkan", Toast.LENGTH_LONG).show();
    }

    private void scheduleAlarm(String name, String hhmm) {
        try {
            String[] parts = hhmm.split(":");
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, Integer.parseInt(parts[0]));
            cal.set(Calendar.MINUTE, Integer.parseInt(parts[1]));
            cal.set(Calendar.SECOND, 0);
            if (cal.getTimeInMillis() <= System.currentTimeMillis()) return;
            Intent intent = new Intent(this, PrayerAlarmReceiver.class);
            intent.putExtra("prayer_name", name);
            PendingIntent pi = PendingIntent.getBroadcast(this, name.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(), pi);
        } catch (Exception ignored) {}
    }

    private void registerCompass() {
        Sensor accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        Sensor mag = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
        if (accel != null) sensorManager.registerListener(this, accel, SensorManager.SENSOR_DELAY_UI);
        if (mag != null) sensorManager.registerListener(this, mag, SensorManager.SENSOR_DELAY_UI);
    }

    @Override protected void onPause() {
        super.onPause();
        if (sensorManager != null) sensorManager.unregisterListener(this);
    }

    @Override protected void onResume() {
        super.onResume();
        if (compassView != null) registerCompass();
    }

    @Override public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) { System.arraycopy(event.values, 0, gravity, 0, 3); hasGravity = true; }
        if (event.sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD) { System.arraycopy(event.values, 0, geomagnetic, 0, 3); hasGeomagnetic = true; }
        if (hasGravity && hasGeomagnetic && compassView != null) {
            float[] r = new float[9];
            float[] i = new float[9];
            if (SensorManager.getRotationMatrix(r, i, gravity, geomagnetic)) {
                float[] orientation = new float[3];
                SensorManager.getOrientation(r, orientation);
                compassView.azimuth = (float) Math.toDegrees(orientation[0]);
                compassView.invalidate();
            }
        }
    }
    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private double qiblaBearing() {
        if (currentLocation == null) return 0;
        double lat1 = Math.toRadians(currentLocation.getLatitude());
        double lon1 = Math.toRadians(currentLocation.getLongitude());
        double lat2 = Math.toRadians(21.422487);
        double lon2 = Math.toRadians(39.826206);
        double y = Math.sin(lon2 - lon1);
        double x = Math.cos(lat1) * Math.tan(lat2) - Math.sin(lat1) * Math.cos(lon2 - lon1);
        return (Math.toDegrees(Math.atan2(y, x)) + 360) % 360;
    }

    private int dp(int value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }

    private static class City { String id, name; City(String id, String name) { this.id = id; this.name = name; } }
    private static class PrayerSchedule { String locationName, dateLabel, imsak, subuh, dzuhur, ashar, maghrib, isya; }

    public class CompassView extends View {
        float azimuth = 0;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public CompassView(Context c) { super(c); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth(), h = getHeight();
            int cx = w / 2, cy = h / 2;
            int radius = Math.min(w, h) / 2 - dp(26);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(3)); p.setColor(green);
            canvas.drawCircle(cx, cy, radius, p);
            p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(dp(18)); p.setColor(Color.DKGRAY);
            canvas.drawText("N", cx, cy - radius + dp(28), p);
            canvas.drawText("S", cx, cy + radius - dp(14), p);
            canvas.drawText("W", cx - radius + dp(20), cy + dp(6), p);
            canvas.drawText("E", cx + radius - dp(20), cy + dp(6), p);
            double qibla = qiblaBearing();
            float rotation = (float) qibla - azimuth;
            canvas.save();
            canvas.rotate(rotation, cx, cy);
            Path arrow = new Path();
            arrow.moveTo(cx, cy - radius + dp(45));
            arrow.lineTo(cx - dp(18), cy + dp(28));
            arrow.lineTo(cx, cy + dp(8));
            arrow.lineTo(cx + dp(18), cy + dp(28));
            arrow.close();
            p.setStyle(Paint.Style.FILL); p.setColor(green);
            canvas.drawPath(arrow, p);
            canvas.restore();
            p.setTextSize(dp(16)); p.setColor(Color.DKGRAY); p.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(String.format(Locale.US, "Kiblat %.1f°", qibla), cx, h - dp(20), p);
        }
    }
}
