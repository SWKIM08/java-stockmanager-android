package com.stock_manager_351;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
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
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    // 🎯 ScanActivity에서 가져다 쓸 핵심 공유 데이터 창고
    public static HashMap<String, String> masterDataMap = new HashMap<>();
    public static String pdaNum = "";
    public static String storeCode = "00000"; // 기본값 (파일 읽을 때 자동 갱신됨)

    private EditText etPdaNum;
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

        etPdaNum = findViewById(R.id.et_main_pda_num);
        tvStatus = findViewById(R.id.tv_status);
        btnLoadMaster = findViewById(R.id.btn_load_master);

        setupEnvironment();

        btnLoadMaster.setOnClickListener(v -> {
            String pdaInput = etPdaNum.getText().toString().trim();
            if (pdaInput.isEmpty()) {
                Toast.makeText(this, "PDA 번호를 먼저 입력해 주세요!", Toast.LENGTH_SHORT).show();
                return;
            }
            pdaNum = pdaInput; // PDA 번호 기억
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
        File stockDir = new File(Environment.getExternalStorageDirectory(), "Stock_manager");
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
        if (requestCode == PICK_FILE_REQUEST_CODE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            readMasterFile(data.getData());
        }
    }

    private void readMasterFile(Uri uri) {
        try {
            InputStream inputStream = getContentResolver().openInputStream(uri);
            BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, "EUC-KR"));

            masterDataMap.clear();
            storeCode = "00000"; // 초기화
            String line;
            int count = 0;

            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty() || line.length() < 24) continue;

                // [자동화] 첫 번째 정상 데이터 라인에서 앞 5자리를 잘라 점포코드로 인식합니다.
                if (storeCode.equals("00000")) {
                    try {
                        String rawStore = line.substring(0, 5).replaceAll("[^0-9]", "");
                        if (!rawStore.isEmpty()) {
                            storeCode = String.format(Locale.getDefault(), "%05d", Integer.parseInt(rawStore));
                        }
                    } catch (Exception e) {
                        Log.e("PDA_LOG", "점포코드 추출 에러");
                    }
                }

                try {
                    String rawBarcode = line.substring(5, 18);
                    String rawPrice = line.substring(18, 24);
                    String rawName = line.substring(24);

                    String cleanBarcode = rawBarcode.replaceAll("[^0-9]", "");
                    String formattedData = rawName.trim() + "||" + rawPrice.trim();

                    masterDataMap.put(cleanBarcode, formattedData);
                    count++;
                } catch (Exception e) {
                    Log.w("PDA_LOG", "파싱 에러 줄 건너뜀");
                }
            }
            reader.close();
            inputStream.close();

            // 다음 화면으로 안전하게 진입
            Toast.makeText(this, "점포코드 [" + storeCode + "] 로드 완료. 스캔 시작!", Toast.LENGTH_LONG).show();
            Intent intent = new Intent(MainActivity.this, ScanActivity.class);
            startActivity(intent);

        } catch (Exception e) {
            e.printStackTrace();
            tvStatus.setText("파일 읽기 실패!");
            tvStatus.setTextColor(android.graphics.Color.parseColor("#FF5252"));
        }
    }
}