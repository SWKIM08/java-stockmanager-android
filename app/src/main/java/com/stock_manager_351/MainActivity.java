package com.stock_manager_351;

import android.content.Intent;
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

    // 🎯 [핵심] 다른 화면(ScanActivity)에서도 꺼내 쓸 수 있도록 전역 공용 창고로 선언!
    public static HashMap<String, String> masterDataMap = new HashMap<>();

    private TextView tvStatus;
    private Button btnLoadMaster;
    private static final int PICK_FILE_REQUEST_CODE = 100;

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
        btnLoadMaster = findViewById(R.id.btn_load_master);

        setupEnvironment();

        btnLoadMaster.setOnClickListener(v -> {
            openFilePicker();
        });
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
        if (!stockDir.exists()) stockDir.mkdirs();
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
                readMasterFile(data.getData());
            }
        }
    }

    private void readMasterFile(Uri uri) {
        try {
            InputStream inputStream = getContentResolver().openInputStream(uri);
            BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, "EUC-KR"));

            masterDataMap.clear();
            String line;
            int count = 0;

            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty() || line.length() < 24) continue;
                try {
                    // 어제 검증 완료된 완벽한 칼질(Substring) 규격
                    String rawBarcode = line.substring(5, 18);
                    String rawPrice = line.substring(18, 24);
                    String rawName = line.substring(24);

                    String cleanBarcode = rawBarcode.replaceAll("[^0-9]", "");
                    String formattedData = rawName.trim() + "||" + rawPrice.trim();

                    masterDataMap.put(cleanBarcode, formattedData);
                    count++;
                } catch (Exception e) {
                    Log.w("PDA_LOG", "파싱 에러: " + line);
                }
            }
            reader.close();
            inputStream.close();

            tvStatus.setText("준비 완료! (" + count + "개)");
            tvStatus.setTextColor(android.graphics.Color.parseColor("#00E676"));

            // 🎯 [핵심] 마스터 데이터를 다 읽었으면 스캔 화면(ScanActivity)으로 이동!
            Toast.makeText(this, "스캔 화면으로 이동합니다.", Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(MainActivity.this, ScanActivity.class);
            startActivity(intent);

        } catch (Exception e) {
            e.printStackTrace();
            tvStatus.setText("파일 읽기 실패!");
            tvStatus.setTextColor(android.graphics.Color.parseColor("#FF5252"));
        }
    }
}