package com.stock_manager_351;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ScanActivity extends AppCompatActivity {

    private TextView tvScannedBarcode, tvProductName, tvProductPrice;
    private EditText etSection, etQuantity;
    private Button btnSaveInternal, btnExportJFile;

    private static final String SCAN_ACTION = "device.scanner.EVENT";
    private static final String SCAN_EXTRA_STRING = "EXTRA_EVENT_DECODE_STRING_VALUE";
    private static final String TEMP_FILE_NAME = "internal_temp_scans.txt";

    private String currentBarcodeDigits = "";
    private String currentPriceDigits = "0";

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
                    currentBarcodeDigits = barcode.replaceAll("[^0-9]", "");

                    if (MainActivity.masterDataMap.containsKey(currentBarcodeDigits)) {
                        String savedData = MainActivity.masterDataMap.get(currentBarcodeDigits);
                        String[] parts = savedData.split("\\|\\|");

                        tvProductName.setText("상품명: " + parts[0]);
                        tvProductName.setTextColor(android.graphics.Color.parseColor("#4FC3F7"));

                        currentPriceDigits = (parts.length > 1) ? parts[1] : "0";
                        tvProductPrice.setText("매가: " + currentPriceDigits + "원");
                        tvProductPrice.setTextColor(android.graphics.Color.parseColor("#8BC34A"));
                    } else {
                        currentPriceDigits = "0";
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

        tvScannedBarcode = findViewById(R.id.tv_scanned_barcode);
        tvProductName = findViewById(R.id.tv_product_name);
        tvProductPrice = findViewById(R.id.tv_product_price);

        etSection = findViewById(R.id.et_section);
        etQuantity = findViewById(R.id.et_quantity);
        btnSaveInternal = findViewById(R.id.btn_save_internal);
        btnExportJFile = findViewById(R.id.btn_export_jfile);

        // 1. 임시 내부 저장소에 기록
        btnSaveInternal.setOnClickListener(v -> saveToInternalStorage());

        // 2. 마감 후 실제 외부 J파일 생성
        btnExportJFile.setOnClickListener(v -> exportToJFile());
    }

    private void saveToInternalStorage() {
        String section = etSection.getText().toString().trim();
        String qty = etQuantity.getText().toString().trim();

        if (section.isEmpty() || qty.isEmpty()) {
            Toast.makeText(this, "섹션과 수량을 입력해 주세요.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (currentBarcodeDigits.isEmpty()) {
            Toast.makeText(this, "바코드를 먼저 스캔하세요.", Toast.LENGTH_SHORT).show();
            return;
        }

        // 🎯 규격화 조립식 칼질 시작 (정확히 46자리 규격 충족)
        String fPda = String.format(Locale.getDefault(), "%1s", MainActivity.pdaNum);
        String fStore = String.format(Locale.getDefault(), "%05d", Integer.parseInt(MainActivity.storeCode));
        String fBarcode = String.format(Locale.getDefault(), "%013d", Long.parseLong(currentBarcodeDigits));
        String fTime = new SimpleDateFormat("HHmmss", Locale.getDefault()).format(new Date());
        String fPrice = String.format(Locale.getDefault(), "%06d", Integer.parseInt(currentPriceDigits)); // 0으로 채우는 6자리 숫자
        String fQty = String.format(Locale.getDefault(), "%05d", Integer.parseInt(qty));
        String fSection = String.format(Locale.getDefault(), "%02d", Integer.parseInt(section));
        String fDate = new SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(new Date());

        String final46Line = fPda + fStore + fBarcode + fTime + fPrice + fQty + fSection + fDate;

        // 보안구역 내부 파일(invisible)에 임시 추가 기입
        File internalFile = new File(getFilesDir(), TEMP_FILE_NAME);
        try (FileWriter fw = new FileWriter(internalFile, true);
             BufferedWriter bw = new BufferedWriter(fw)) {

            bw.write(final46Line);
            bw.newLine();

            Toast.makeText(this, "내부 저장소에 기록되었습니다.", Toast.LENGTH_SHORT).show();

            // 다음 작업을 위한 부분 초기화 (섹션은 유지)
            etQuantity.setText("");
            tvScannedBarcode.setText("스캔 대기중...");
            tvProductName.setText("상품명: -");
            tvProductPrice.setText("매가: -");
            currentBarcodeDigits = "";
            currentPriceDigits = "0";

        } catch (IOException e) {
            e.printStackTrace();
            Toast.makeText(this, "내부 저장 실패!", Toast.LENGTH_SHORT).show();
        }
    }

    private void exportToJFile() {
        File internalFile = new File(getFilesDir(), TEMP_FILE_NAME);

        // 내보낼 내역이 없는 경우 예외 커트
        if (!internalFile.exists() || internalFile.length() == 0) {
            Toast.makeText(this, "저장된 임시 데이터가 없습니다.", Toast.LENGTH_SHORT).show();
            return;
        }

        // 📄 파일명 지정: J_yyyymmddhhmmss.txt
        String timeStamp = new SimpleDateFormat("yyyyMMddHHmmss", Locale.getDefault()).format(new Date());
        String jFileName = "J_" + timeStamp + ".txt";

        File stockDir = new File(Environment.getExternalStorageDirectory(), "Stock_manager");
        if (!stockDir.exists()) stockDir.mkdirs();
        File externalJFile = new File(stockDir, jFileName);

        // 복사 및 파일 출력 작업
        try (BufferedReader br = new BufferedReader(new FileReader(internalFile));
             BufferedWriter bw = new BufferedWriter(new FileWriter(externalJFile))) {

            String line;
            while ((line = br.readLine()) != null) {
                bw.write(line);
                bw.newLine();
            }
            bw.flush();

            // 🧹 완벽하게 전송 완료되었으므로 임시 내부 저장소 비우기
            if (internalFile.delete()) {
                Log.d("PDA_LOG", "임시 파일 청소 성공");
            }

            Toast.makeText(this, jFileName + " 파일 생성 및 내보내기 성공!", Toast.LENGTH_LONG).show();

        } catch (IOException e) {
            e.printStackTrace();
            Toast.makeText(this, "J파일 생성 실패!", Toast.LENGTH_SHORT).show();
        }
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