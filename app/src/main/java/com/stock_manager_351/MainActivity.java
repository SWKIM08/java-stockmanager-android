package com.stock_manager_351;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;

public class MainActivity extends AppCompatActivity {
    private HashMap<String, String> masterDataMap = new HashMap<>();

    private TextView tvStatus;
    private TextView tvScannedBarcode;
    private TextView tvProductName;
    private TextView tvProductPrice;
    private TextView tvRawBarcode;
    private Button btnLoadMaster;

    private static final int PICK_FILE_REQUEST_CODE = 100;
    private static final String SCAN_ACTION = "device.scanner.EVENT";
    private static final String SCAN_EXTRA_STRING = "EXTRA_EVENT_DECODE_STRING_VALUE";

    // 🎯 [수정된 부분] 어떤 형태든 무조건 바코드를 잡아내는 강력한 수신기
    private BroadcastReceiver scanReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (SCAN_ACTION.equals(intent.getAction())) {
                String barcode = intent.getStringExtra(SCAN_EXTRA_STRING);

                if (barcode == null || barcode.trim().isEmpty()) {
                    byte[] barcodeBytes = intent.getByteArrayExtra("EXTRA_EVENT_DECODE_VALUE");
                    if (barcodeBytes != null) {
                        barcode = new String(barcodeBytes);
                    }
                }

                if (barcode != null && !barcode.trim().isEmpty()) {
                    barcode = barcode.trim();

                    tvScannedBarcode.setText(barcode);
                    tvRawBarcode.setText("[ 스캔된 값: " + barcode + " ]");

                    // 🎯 [핵심 3] 스캔된 바코드에서도 무조건 '숫자'만 남깁니다. (\n, 특수문자 파괴)
                    String searchKey = barcode.replaceAll("[^0-9]", "");

                    if (masterDataMap.isEmpty()) {
                        tvProductName.setText("상품명: 마스터 데이터를 불러오세요");
                        tvProductName.setTextColor(android.graphics.Color.parseColor("#FFB300"));
                        tvProductPrice.setText("매가: -");

                    } else if (masterDataMap.containsKey(searchKey)) {
                        // 🎯 [핵심 4] 저장해둔 "상품명||매가"를 꺼내서 분리합니다.
                        String savedData = masterDataMap.get(searchKey);
                        String[] parts = savedData.split("\\|\\|"); // "||" 기호로 반갈죽!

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
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        tvStatus = findViewById(R.id.tv_status);
        tvScannedBarcode = findViewById(R.id.tv_scanned_barcode);
        tvProductName = findViewById(R.id.tv_product_name);
        tvProductPrice = findViewById(R.id.tv_product_price);
        tvRawBarcode = findViewById(R.id.tv_raw_barcode);
        btnLoadMaster = findViewById(R.id.btn_load_master);

        setupEnvironment();

        // [독립 기능] 마스터 데이터 불러오기 버튼
        btnLoadMaster.setOnClickListener(v -> {
            openFilePicker();
        });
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

    private void setupEnvironment() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                Toast.makeText(this, "'모든 파일 관리' 권한을 허용해 주세요.", Toast.LENGTH_LONG).show();
                Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                Uri uri = Uri.fromParts("package", getPackageName(), null);
                intent.setData(uri);
                startActivity(intent);
                return;
            }
        }
        createRootStockFolder();
    }

    private void createRootStockFolder() {
        File rootDir = Environment.getExternalStorageDirectory();
        File stockDir = new File(rootDir, "Stock_manager");
        if (!stockDir.exists()) {
            stockDir.mkdirs();
        }
    }

    private void openFilePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, PICK_FILE_REQUEST_CODE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_FILE_REQUEST_CODE && resultCode == RESULT_OK) {
            if (data != null && data.getData() != null) {
                Uri fileUri = data.getData();
                readMasterFile(fileUri);
            }
        }
    }

    private void readMasterFile(Uri uri) {
        try {
            InputStream inputStream = getContentResolver().openInputStream(uri);
            // 한글 처리를 위해 EUC-KR(또는 KSC5601) 세팅. 만약 깨지면 "UTF-8"로 되돌리세요!
            BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, "EUC-KR"));

            masterDataMap.clear();
            String line;
            int count = 0;

            while ((line = reader.readLine()) != null) {
                // 방어 코드: 빈 줄이거나 글자 수가 너무 짧은 줄은 무시
                if (line.trim().isEmpty() || line.length() < 24) continue;

                try {
                    // 유저님이 주신 규격에 맞게 정확히 칼질합니다.
                    String rawBarcode = line.substring(5, 18); // 5번째부터 13자리 (바코드)
                    String rawPrice = line.substring(18, 24);  // 18번째부터 6자리 (매가)
                    String rawName = line.substring(24);       // 24번째부터 끝까지 (상품명)

                    // [핵심 1] 바코드에서 숫자만 뽑아냅니다. (보이지 않는 엔터, 공백 완벽 제거)
                    String cleanBarcode = rawBarcode.replaceAll("[^0-9]", "");

                    // [핵심 2] 서랍장에 넣을 때 "상품명||매가" 형태로 결합해서 저장합니다.
                    String formattedData = rawName.trim() + "||" + rawPrice.trim();

                    masterDataMap.put(cleanBarcode, formattedData);
                    count++;
                } catch (Exception e) {
                    Log.w("PDA_LOG", "데이터 파싱 에러 (무시됨): " + line);
                }
            }
            reader.close();
            inputStream.close();

            tvStatus.setText("데이터 준비 완료!\n(총 " + count + "개 로드됨)");
            tvStatus.setTextColor(android.graphics.Color.parseColor("#00E676"));

        } catch (Exception e) {
            e.printStackTrace();
            tvStatus.setText("파일 읽기 실패! 다시 시도해주세요.");
            tvStatus.setTextColor(android.graphics.Color.parseColor("#FF5252"));
        }
    }
}