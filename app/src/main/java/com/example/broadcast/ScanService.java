package com.example.broadcast;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import iwedia.dtv.route.broadcast.BroadcastRouteControl;
import iwedia.dtv.scan.ScanListener;
import com.iwedia.dtv.scan.ScanInstallStatus;

public class ScanService extends Service {

    private static final String TAG = "ScanService";
    public static final String EXTRA_URL = "scan_url";
    public static final String ACTION_SCAN_FINISHED = "com.example.broadcast.SCAN_FINISHED";
    public static final String ACTION_SCAN_PROGRESS = "com.example.broadcast.SCAN_PROGRESS";
    public static final String ACTION_SCAN_SERVICE_NAME = "com.example.broadcast.SCAN_SERVICE_NAME";
    private static final String CHANNEL_ID = "scan_channel";

    private ComediaManager comedia;
    private int installRouteId = -1;

    private boolean scanStarted = false;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        startForeground(1, buildNotification("Scan started..."));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String scanUrl = intent.getStringExtra(EXTRA_URL);
        scanStarted = false;
        try {
            Runtime.getRuntime().exec("am force-stop com.iwedia.comedia.service");
            Thread.sleep(2000);
            Runtime.getRuntime().exec(
                    "am start-foreground-service -a com.iwedia.ComediaService.START_SERVICE " +
                            "-n com.iwedia.comedia.service/.ComediaService");
            Thread.sleep(3000);
        } catch (Exception e) {
            Log.e(TAG, "Restart failed", e);
        }

        comedia = ComediaManager.getInstance();
        comedia.disconnect();

        try {
            java.lang.reflect.Field f = ComediaManager.class.getDeclaredField("instance");
            f.setAccessible(true);
            f.set(null, null);
        } catch (Exception e) { Log.e(TAG, "Reset failed", e); }

        comedia = ComediaManager.getInstance();
        comedia.init(this, () -> startScan(scanUrl));
        return START_NOT_STICKY;
    }

    private void startScan(String scanUrl) {
        if (scanStarted) {
            Log.d(TAG, "Scan already started, ignoring");
            return;
        }
        scanStarted = true;
        try {
            BroadcastRouteControl brc = comedia.getBroadcastRouteControl();
            installRouteId = brc.getInstallRoute(0, 0);
            comedia.getScanControl().registerListener(scanListener);
            comedia.getScanControl().appendList(false);
            comedia.getScanControl().autoScan(installRouteId, scanUrl);
            Log.d(TAG, "Scan started: " + scanUrl);
        } catch (Exception e) {
            Log.e(TAG, "Scan failed", e);
            scanStarted = false;
            stopSelf();
        }
    }

    private final ScanListener scanListener = new ScanListener() {
        @Override
        public void scanFinished(int routeId) {
            Log.d(TAG, "SCAN FINISHED!");
            int count = 0;
            try {
                count = comedia.getServiceControl().getServiceListCount(0);
            } catch (Exception e) {
                Log.e(TAG, "getServiceListCount error", e);
            }
            Log.d(TAG, "Kanala: " + count);

            BroadcastTvInputService.syncChannels(ScanService.this, comedia);
            updateNotification("Scan finished! Channels: " + count);
            Intent intent = new Intent(ACTION_SCAN_FINISHED);
            intent.setPackage(getPackageName());
            intent.putExtra("count", count);
            sendBroadcast(intent);
            comedia.getScanControl().unregisterListener(this);
            comedia.disconnect();
            stopSelf();
        }

        @Override
        public void scanProgressChanged(int routeId, int value) {
            updateNotification("Scan: " + value + "%");
            Intent intent = new Intent(ACTION_SCAN_PROGRESS);
            intent.setPackage(getPackageName());
            intent.putExtra("progress", value);
            sendBroadcast(intent);
        }

        @Override
        public void installServiceTVName(int routeId, String name) {
            Log.d(TAG, "Servis: " + name);
            Intent intent = new Intent(ACTION_SCAN_SERVICE_NAME);
            intent.setPackage(getPackageName());
            intent.putExtra("name", name);
            sendBroadcast(intent);
        }

        @Override
        public void scanAborted(int routeId, int reason) {
            Log.d(TAG, "Scan aborted: " + reason);
            stopSelf();
        }

        @Override public void installStatus(ScanInstallStatus s) {}
        @Override public void scanTunFrequency(int r, int f) {}
        @Override public void installServiceRADIOName(int r, String n) {}
        @Override public void installServiceDATAName(int r, String n) {}
        @Override public void installServiceTVNumber(int r, int n) {}
        @Override public void installServiceRADIONumber(int r, int n) {}
        @Override public void installServiceDATANumber(int r, int n) {}
        @Override public void antennaConnected(int r, boolean c) {}
        @Override public void signalQuality(int r, int q) {}
        @Override public void signalStrength(int r, int s) {}
        @Override public void signalBer(int r, int b) {}
        @Override public void scanNoServiceSpace(int r) {}
        @Override public void tunerLocked(int r, boolean l) {}
        @Override public void networkChanged(int r) {}
        @Override public void sat2ipServerDropped(int r) {}
        @Override public void triggerStatus(int r) {}
        @Override public void signalLost() {}
        @Override public void signalReturned() {}
    };

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Scan", NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
    }

    private Notification buildNotification(String text) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return new Notification.Builder(this, CHANNEL_ID)
                    .setContentTitle("Broadcast Scan")
                    .setContentText(text)
                    .setSmallIcon(android.R.drawable.ic_menu_search)
                    .build();
        } else {
            return new Notification.Builder(this)
                    .setContentTitle("Broadcast Scan")
                    .setContentText(text)
                    .setSmallIcon(android.R.drawable.ic_menu_search)
                    .build();
        }
    }

    private void updateNotification(String text) {
        getSystemService(NotificationManager.class).notify(1, buildNotification(text));
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}