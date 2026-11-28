package com.example.broadcast;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import androidx.core.content.ContextCompat;

public class SetupActivity extends Activity {
    private static final String TAG = "SetupActivity";
    private TextView tvStatus;
    private Button btnScan;
    private Button btnFinish;
    private EditText etScanUrl;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final BroadcastReceiver scanReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            Log.d(TAG, "onReceive: " + intent.getAction());
            if (ScanService.ACTION_SCAN_FINISHED.equals(intent.getAction())) {
                int count = intent.getIntExtra("count", 0);
                Log.d(TAG, "Sken zavrsen, kanala: " + count);
                setStatus("Sken zavrsen! Kanala: " + count);
                btnScan.setEnabled(true);
                btnFinish.setVisibility(android.view.View.VISIBLE);
            } else if (ScanService.ACTION_SCAN_PROGRESS.equals(intent.getAction())) {
                int progress = intent.getIntExtra("progress", 0);
                setStatus("Sken: " + progress + "%");
            } else if (ScanService.ACTION_SCAN_SERVICE_NAME.equals(intent.getAction())) {
                String name = intent.getStringExtra("name");
                setStatus("Pronadjen: " + name);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_setup);

        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        tvStatus = findViewById(R.id.tvStatus);
        btnScan = findViewById(R.id.btnScan);
        etScanUrl = findViewById(R.id.etScanUrl);
        btnFinish = findViewById(R.id.btnFinish);

        btnScan.setOnClickListener(v -> startScan());
        btnFinish.setVisibility(android.view.View.GONE);
        btnFinish.setOnClickListener(v -> {
            setResult(RESULT_OK);
            finish();
        });

        IntentFilter filter = new IntentFilter();
        filter.addAction(ScanService.ACTION_SCAN_FINISHED);
        filter.addAction(ScanService.ACTION_SCAN_PROGRESS);
        filter.addAction(ScanService.ACTION_SCAN_SERVICE_NAME);
        ContextCompat.registerReceiver(this, scanReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED);

        setStatus("Pritisni Scan");
    }

    private void startScan() {
        String scanUrl = etScanUrl.getText().toString().trim();
        if (scanUrl.isEmpty()) {
            setStatus("Unesite URL fajla");
            return;
        }
        Intent intent = new Intent(this, ScanService.class);
        intent.putExtra(ScanService.EXTRA_URL, scanUrl);
        startService(intent);
        setStatus("Sken pokrenut...");
        btnScan.setEnabled(false);
    }

    private void setStatus(String msg) {
        runOnUiThread(() -> tvStatus.setText(msg));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try {
            unregisterReceiver(scanReceiver);
        } catch (Exception e) {
            Log.e(TAG, "onDestroy error", e);
        }
    }
}