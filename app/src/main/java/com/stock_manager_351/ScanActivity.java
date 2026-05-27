package com.stock_manager_351;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class ScanActivity extends AppCompatActivity {

    private TextView tvScannedBarcode, tvRawBarcode, tvProductName, tvProductPrice;

    private static final String SCAN_ACTION = "device.scanner.EVENT";
    private static final String SCAN_EXTRA_STRING = "EXTRA_EVENT_DECODE_STRING_VALUE";

    // 🎯 메인에 있던 스캐너 무조건 잡아내는 만능 수신기를 이쪽으로 이사했습니다.
    private BroadcastReceiver scanReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (SCAN_ACTION.equals(intent.getAction())) {
                String barcode = intent.getStringExtra(SCAN_EXTRA_STRING);

                if (barcode == null || barcode.trim().isEmpty()) {
                    byte[] barcodeBytes = intent.getByteArrayExtra("EXTRA_EVENT_DECODE_VALUE");
                    if (barcodeBytes != null) barcode = new String(barcodeBytes);
                }

                if (barcode != null && !barcode.trim().isEmpty()) {
                    barcode = barcode.trim();
                    tvScannedBarcode.setText(barcode);
                    tvRawBarcode.setText("[ 스캔된 값: " + barcode + " ]");

                    String searchKey = barcode.replaceAll("[^0-9]", "");

                    // 🎯 [핵심] MainActivity에 저장된 공용 창고(masterDataMap)를 열어 매칭합니다.
                    if (MainActivity.masterDataMap.containsKey(searchKey)) {
                        String savedData = MainActivity.masterDataMap.get(searchKey);
                        String[] parts = savedData.split("\\|\\|");

                        String name = parts[0];
                        String price = (parts.length > 1) ? parts[1] : "0";

                        tvProductName.setText("상품명: " + name);
                        tvProductName.setTextColor(android.graphics.Color.parseColor("#4FC3F7"));
                        tvProductPrice.setText("매가: " + price + "원");
                        tvProductPrice.setTextColor(android.graphics.Color.parseColor("#8BC34A"));
                    } else {
                        tvProductName.setText("상품명: 등록되지 않은 상품");
                        tvProductName.setTextColor(android.graphics.Color.parseColor("#FF5252"));
                        tvProductPrice.setText("매가: -");
                    }
                }
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_scan);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.tv_scanned_barcode), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        tvScannedBarcode = findViewById(R.id.tv_scanned_barcode);
        tvRawBarcode = findViewById(R.id.tv_raw_barcode);
        tvProductName = findViewById(R.id.tv_product_name);
        tvProductPrice = findViewById(R.id.tv_product_price);
    }

    @android.annotation.SuppressLint("UnspecifiedRegisterReceiverFlag")
    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter filter = new IntentFilter(SCAN_ACTION);
        filter.addCategory("android.intent.category.DEFAULT");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(scanReceiver, filter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(scanReceiver, filter);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        unregisterReceiver(scanReceiver);
    }
}