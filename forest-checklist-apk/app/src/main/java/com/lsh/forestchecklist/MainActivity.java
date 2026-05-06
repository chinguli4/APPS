package com.lsh.forestchecklist;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.DatePicker;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    private static final String APP_VERSION = "0.6.0";
    private static final String STEP_ALL = "전체 점검";
    private static final int SORT_CREATED = 0;
    private static final int SORT_NAME = 1;
    private static final int REQUEST_CREATE_PDF = 7101;
    private static final String[] ROLES = {"공무원", "설계자", "사업시행자", "감리자"};
    private static final String[] OPERATIONS = {
            "조림사업", "풀베기", "덩굴제거", "어린나무가꾸기", "가지치기", "솎아베기",
            "천연림보육", "천연림개량", "산불예방 숲가꾸기", "공익림기능증진"
    };
    private static final String[] STATUS = {"적합", "조건부", "부적합", "해당없음", "확인불가"};
    private static final String[] META_KEYS = {
            "meta_project", "meta_location", "meta_area", "meta_inspector", "meta_date", "meta_note"
    };
    private static final String SKIP_NOTE = "스킵: 점검 시점상 해당 없음";

    private SharedPreferences prefs;
    private String selectedRole;
    private String selectedOperation;
    private String selectedStep;
    private int screen = 1;
    private int savedSortMode = SORT_CREATED;
    private final ArrayList<String> pendingPdfFilePaths = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("forest_checklist", MODE_PRIVATE);
        showRoleScreen();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_CREATE_PDF) {
            return;
        }
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            pendingPdfFilePaths.clear();
            return;
        }
        ArrayList<File> files = new ArrayList<>();
        for (String path : pendingPdfFilePaths) {
            File file = new File(path);
            if (file.exists() && file.getName().endsWith(".txt")) {
                files.add(file);
            }
        }
        pendingPdfFilePaths.clear();
        if (files.size() == 0) {
            Toast.makeText(this, "PDF로 내보낼 파일을 찾을 수 없습니다.", Toast.LENGTH_LONG).show();
            return;
        }
        Uri uri = data.getData();
        OutputStream output = null;
        try {
            output = getContentResolver().openOutputStream(uri);
            if (output == null) {
                Toast.makeText(this, "PDF 파일을 열 수 없습니다.", Toast.LENGTH_LONG).show();
                return;
            }
            writeInspectionsPdf(files, output);
            Toast.makeText(this, "PDF 내보내기 완료", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "PDF 내보내기 실패: " + e.getMessage(), Toast.LENGTH_LONG).show();
        } finally {
            if (output != null) {
                try {
                    output.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    private void showRoleScreen() {
        screen = 1;
        selectedRole = null;
        selectedOperation = null;
        selectedStep = null;
        LinearLayout root = createScreen("역할 선택", "숲가꾸기 품질관리 체크리스트");
        for (String role : ROLES) {
            final String roleValue = role;
            Button button = optionButton(role);
            button.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedRole = roleValue;
                    showOperationScreen();
                }
            });
            root.addView(button, buttonParams());
        }

        Button saved = optionButton("저장 목록");
        styleButtonInfo(saved);
        saved.setGravity(Gravity.CENTER);
        saved.setTextSize(16);
        saved.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSavedFilesScreen();
            }
        });
        LinearLayout.LayoutParams savedParams = buttonParams();
        savedParams.setMargins(0, dp(18), 0, dp(5));
        root.addView(saved, savedParams);

        TextView credit = new TextView(this);
        credit.setText("제작: 동부지방산림청 산림경영과\n2026. 5. 6.");
        credit.setTextSize(13);
        credit.setTextColor(Color.rgb(105, 115, 105));
        credit.setGravity(Gravity.CENTER);
        credit.setLineSpacing(dp(2), 1.0f);
        LinearLayout.LayoutParams creditParams = matchWrap();
        creditParams.setMargins(0, dp(24), 0, 0);
        root.addView(credit, creditParams);
    }

    private void showOperationScreen() {
        screen = 2;
        LinearLayout root = createScreen("작업종 선택", selectedRole);
        addBackButton(root, "역할 다시 선택", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showRoleScreen();
            }
        });
        for (String operation : OPERATIONS) {
            final String operationValue = operation;
            Button button = optionButton(operation);
            button.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedOperation = operationValue;
                    selectedStep = null;
                    showStepScreen();
                }
            });
            root.addView(button, buttonParams());
        }
    }

    private void showStepScreen() {
        screen = 3;
        LinearLayout root = createScreen("점검 범위 선택", selectedRole + " / " + selectedOperation);
        addBackButton(root, "작업종 다시 선택", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showOperationScreen();
            }
        });

        for (String step : stepsForRole(selectedRole)) {
            addStepOption(root, step);
        }

        Button all = optionButton(STEP_ALL + " (" + checklistItemCount(STEP_ALL) + "개)");
        styleButtonAttention(all);
        all.setTextSize(16);
        all.setGravity(Gravity.CENTER);
        all.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startChecklist(STEP_ALL);
            }
        });
        LinearLayout.LayoutParams allParams = buttonParams();
        allParams.setMargins(0, dp(18), 0, dp(5));
        root.addView(all, allParams);
    }

    private void addStepOption(LinearLayout root, final String step) {
        Button button = optionButton(step + " (" + checklistItemCount(step) + "개)");
        button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startChecklist(step);
            }
        });
        root.addView(button, buttonParams());
    }

    private void startChecklist(String step) {
        selectedStep = step;
        ensureDefaultInspectionDate();
        showChecklistScreen();
    }

    private int checklistItemCount(String step) {
        int count = 0;
        List<Group> groups = buildChecklistGroups(selectedRole, selectedOperation, step);
        for (Group group : groups) {
            count += group.items.length;
        }
        return count;
    }

    private void showChecklistScreen() {
        screen = 4;
        LinearLayout root = createScreen(selectedOperation, selectedRole + " / " + selectedStep);
        addBackButton(root, "점검 범위 다시 선택", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showStepScreen();
            }
        });
        addMetadataFields(root);

        List<Group> groups = buildChecklistGroups(selectedRole, selectedOperation, selectedStep);
        ArrayList<ChecklistItemRef> refs = checklistRefs(groups, selectedRole, selectedOperation, selectedStep);
        ChecklistItemRef next = firstUnchecked(refs);
        addNextTodoCard(root, refs, next);

        TextView todoHeader = sectionHeader("해야 할 항목");
        root.addView(todoHeader, matchWrap());
        boolean expanded = true;
        for (Group group : groups) {
            boolean added = addTodoGroup(root, group, expanded, next == null ? "" : next.itemKey);
            if (added) {
                expanded = false;
            }
        }
        addCompletedSection(root, refs);
        addSaveButton(root);
    }

    private LinearLayout createScreen(String titleText, String subtitleText) {
        FrameLayout screenRoot = new FrameLayout(this);
        screenRoot.setBackgroundColor(Color.rgb(246, 248, 244));

        ScrollView scrollView = new ScrollView(this);
        scrollView.setClipToPadding(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(
                dp(18),
                dp(22) + getSystemBarHeight("status_bar_height"),
                dp(18),
                dp(84) + getSystemBarHeight("navigation_bar_height")
        );
        root.setBackgroundColor(Color.rgb(246, 248, 244));
        scrollView.addView(root);
        screenRoot.addView(scrollView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setPadding(0, 0, dp(78), dp(5));
        root.addView(headerRow, matchWrap());

        TextView title = new TextView(this);
        title.setText(titleText);
        title.setTextSize(24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.rgb(31, 71, 44));
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1
        );
        headerRow.addView(title, titleParams);

        Button home = new Button(this);
        home.setAllCaps(false);
        home.setText("처음");
        home.setTextSize(13);
        home.setTextColor(Color.rgb(30, 58, 43));
        home.setPadding(dp(10), dp(3), dp(10), dp(3));
        home.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showRoleScreen();
            }
        });
        FrameLayout.LayoutParams homeParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.RIGHT
        );
        homeParams.setMargins(0, dp(12) + getSystemBarHeight("status_bar_height"), dp(12), 0);
        screenRoot.addView(home, homeParams);

        TextView subtitle = new TextView(this);
        subtitle.setText(subtitleText);
        subtitle.setTextSize(14);
        subtitle.setTextColor(Color.rgb(83, 93, 82));
        subtitle.setPadding(0, 0, 0, dp(15));
        root.addView(subtitle, matchWrap());

        setContentView(screenRoot);
        return root;
    }

    private Button optionButton(String text) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(text);
        button.setTextSize(17);
        button.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        button.setPadding(dp(14), dp(12), dp(14), dp(12));
        styleButtonDefault(button);
        return button;
    }

    private void addBackButton(LinearLayout root, String label, View.OnClickListener listener) {
        Button button = optionButton(label);
        styleButtonSecondary(button);
        button.setTextSize(14);
        button.setOnClickListener(listener);
        root.addView(button, buttonParams());
    }

    private void styleButtonDefault(Button button) {
        styleButton(button,
                Color.rgb(235, 245, 237),
                Color.rgb(24, 65, 39),
                Color.rgb(130, 166, 136));
    }

    private void styleButtonPrimary(Button button) {
        styleButton(button,
                Color.rgb(31, 94, 59),
                Color.WHITE,
                Color.rgb(31, 94, 59));
        button.setTypeface(Typeface.DEFAULT_BOLD);
    }

    private void styleButtonSecondary(Button button) {
        styleButton(button,
                Color.rgb(242, 245, 248),
                Color.rgb(45, 56, 66),
                Color.rgb(172, 184, 194));
    }

    private void styleButtonInfo(Button button) {
        styleButton(button,
                Color.rgb(229, 241, 250),
                Color.rgb(24, 68, 106),
                Color.rgb(103, 153, 194));
    }

    private void styleButtonAttention(Button button) {
        styleButton(button,
                Color.rgb(255, 246, 219),
                Color.rgb(92, 63, 8),
                Color.rgb(197, 148, 44));
    }

    private void styleButtonDanger(Button button) {
        styleButton(button,
                Color.rgb(253, 235, 234),
                Color.rgb(128, 35, 31),
                Color.rgb(212, 105, 99));
    }

    private void styleButton(Button button, int backgroundColor, int textColor, int strokeColor) {
        GradientDrawable background = new GradientDrawable();
        background.setShape(GradientDrawable.RECTANGLE);
        background.setColor(backgroundColor);
        background.setCornerRadius(dp(8));
        background.setStroke(dp(1), strokeColor);
        button.setBackground(background);
        button.setTextColor(textColor);
    }

    private void addMetadataFields(LinearLayout root) {
        TextView header = sectionHeader("현장 정보");
        header.setPadding(0, dp(8), 0, dp(8));
        root.addView(header, matchWrap());
        addStoredField(root, "사업명", "meta_project");
        addStoredField(root, "위치 / 임반", "meta_location");
        addStoredField(root, "면적", "meta_area");
        addStoredField(root, "점검자", "meta_inspector");
        addDateField(root, "점검일", "meta_date");
        addStoredField(root, "비고", "meta_note");
    }

    private void addStoredField(LinearLayout root, String hint, String key) {
        EditText field = new EditText(this);
        field.setHint(hint);
        field.setText(draftValue(key));
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT);
        field.setTextSize(15);
        field.setPadding(dp(10), dp(4), dp(10), dp(4));
        field.addTextChangedListener(new SimpleWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                prefs.edit().putString(draftKey(key), s.toString()).apply();
            }
        });
        root.addView(field, matchWrap());
    }

    private void addDateField(LinearLayout root, String hint, final String key) {
        final EditText field = new EditText(this);
        field.setHint(hint);
        field.setText(draftValue(key));
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_NULL);
        field.setFocusable(false);
        field.setClickable(true);
        field.setTextSize(15);
        field.setPadding(dp(10), dp(4), dp(10), dp(4));
        field.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showDatePicker(field, key);
            }
        });
        root.addView(field, matchWrap());
    }

    private void showDatePicker(final EditText field, final String key) {
        Calendar calendar = calendarFromDate(draftValue(key));
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                new DatePickerDialog.OnDateSetListener() {
                    @Override
                    public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
                        String value = formatDateValue(year, month, dayOfMonth);
                        field.setText(value);
                        prefs.edit().putString(draftKey(key), value).apply();
                    }
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );
        dialog.show();
    }

    private Calendar calendarFromDate(String value) {
        Calendar calendar = Calendar.getInstance(Locale.KOREA);
        if (value == null || value.trim().length() == 0) {
            return calendar;
        }
        try {
            Date date = new SimpleDateFormat("yyyy-MM-dd", Locale.KOREA).parse(value.trim());
            if (date != null) {
                calendar.setTime(date);
            }
        } catch (Exception ignored) {
        }
        return calendar;
    }

    private String formatDateValue(int year, int month, int dayOfMonth) {
        Calendar calendar = Calendar.getInstance(Locale.KOREA);
        calendar.set(Calendar.YEAR, year);
        calendar.set(Calendar.MONTH, month);
        calendar.set(Calendar.DAY_OF_MONTH, dayOfMonth);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.KOREA).format(calendar.getTime());
    }

    private String todayText() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.KOREA).format(new Date());
    }

    private void ensureDefaultInspectionDate() {
        if (draftValue("meta_date").length() == 0) {
            prefs.edit().putString(draftKey("meta_date"), todayText()).apply();
        }
    }

    private String draftValue(String key) {
        return prefs.getString(draftKey(key), "");
    }

    private String draftValue(String key, String fallback) {
        String value = prefs.getString(draftKey(key), "");
        return value.length() == 0 ? fallback : value;
    }

    private String draftKey(String key) {
        return draftKey(selectedRole, selectedOperation, selectedStep, key);
    }

    private String draftKey(String role, String operation, String step, String key) {
        return "draft|" + valueOrEmpty(role) + "|" + valueOrEmpty(operation) + "|" + valueOrEmpty(step) + "|" + key;
    }

    private String valueOrEmpty(String value) {
        return value == null ? "" : value;
    }

    private void addNextTodoCard(LinearLayout root, ArrayList<ChecklistItemRef> refs, ChecklistItemRef next) {
        TextView header = sectionHeader("다음 확인 항목");
        header.setPadding(0, dp(14), 0, dp(7));
        root.addView(header, matchWrap());

        TextView progress = new TextView(this);
        int done = checkedCount(refs);
        progress.setText(done + " / " + refs.size() + " 항목 확인 완료");
        progress.setTextSize(14);
        progress.setTextColor(Color.rgb(83, 93, 82));
        progress.setPadding(0, 0, 0, dp(8));
        root.addView(progress, matchWrap());

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(10), dp(12), dp(12));
        card.setBackgroundColor(Color.WHITE);

        if (next == null) {
            TextView complete = new TextView(this);
            complete.setText("모든 항목을 확인했습니다. 특이사항을 검토한 뒤 저장하세요.");
            complete.setTextSize(16);
            complete.setTypeface(Typeface.DEFAULT_BOLD);
            complete.setTextColor(Color.rgb(31, 71, 44));
            card.addView(complete, matchWrap());
        } else {
            TextView group = new TextView(this);
            group.setText(next.groupTitle);
            group.setTextSize(13);
            group.setTextColor(Color.rgb(83, 93, 82));
            group.setPadding(0, 0, 0, dp(5));
            card.addView(group, matchWrap());

            TextView item = new TextView(this);
            item.setText(next.itemText);
            item.setTextSize(17);
            item.setTypeface(Typeface.DEFAULT_BOLD);
            item.setTextColor(Color.rgb(32, 39, 32));
            item.setPadding(0, 0, 0, dp(8));
            card.addView(item, matchWrap());

            addCheckAndIssueControls(card, next, true);
        }

        LinearLayout.LayoutParams params = matchWrap();
        params.setMargins(0, 0, 0, dp(10));
        root.addView(card, params);
    }

    private boolean addTodoGroup(LinearLayout root, Group group, boolean expanded, String skipItemKey) {
        ArrayList<ChecklistItemRef> groupItems = new ArrayList<>();
        ArrayList<ChecklistItemRef> visibleItems = new ArrayList<>();
        for (int i = 0; i < group.items.length; i++) {
            ChecklistItemRef ref = checklistRef(group.title, i, group.items[i], selectedRole, selectedOperation, selectedStep);
            if (!isChecked(ref.itemKey)) {
                groupItems.add(ref);
                if (!ref.itemKey.equals(skipItemKey)) {
                    visibleItems.add(ref);
                }
            }
        }
        if (groupItems.size() == 0) {
            return false;
        }

        TextView header = sectionHeader((expanded ? "[-] " : "[+] ") + group.title + " (" + groupItems.size() + ")");
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setVisibility(expanded ? View.VISIBLE : View.GONE);

        header.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean willOpen = content.getVisibility() != View.VISIBLE;
                content.setVisibility(willOpen ? View.VISIBLE : View.GONE);
                header.setText((willOpen ? "[-] " : "[+] ") + group.title + " (" + groupItems.size() + ")");
            }
        });

        root.addView(header, matchWrap());
        addGroupSkipButton(content, group.title, groupItems);
        for (ChecklistItemRef item : visibleItems) {
            addChecklistItem(content, item, false);
        }
        root.addView(content, matchWrap());
        return true;
    }

    private void addGroupSkipButton(LinearLayout root, final String groupTitle, final ArrayList<ChecklistItemRef> groupItems) {
        Button skip = optionButton("이 묶음 전체 스킵 (" + groupItems.size() + ")");
        styleButtonAttention(skip);
        skip.setTextSize(14);
        skip.setGravity(Gravity.CENTER);
        skip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmSkipGroup(groupTitle, groupItems);
            }
        });
        root.addView(skip, buttonParams());
    }

    private void confirmSkipGroup(String groupTitle, final ArrayList<ChecklistItemRef> groupItems) {
        new AlertDialog.Builder(this)
                .setTitle("묶음 스킵")
                .setMessage(groupTitle + " 항목 " + groupItems.size() + "개를 확인 완료로 표시할까요?")
                .setNegativeButton("취소", null)
                .setPositiveButton("스킵", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        skipChecklistItems(groupItems);
                    }
                })
                .show();
    }

    private void skipChecklistItems(ArrayList<ChecklistItemRef> refs) {
        SharedPreferences.Editor editor = prefs.edit();
        for (ChecklistItemRef ref : refs) {
            editor.putString("checked|" + ref.itemKey, "true");
            if (issueText(ref.itemKey).trim().length() == 0) {
                editor.putString("issue|" + ref.itemKey, SKIP_NOTE);
            }
        }
        editor.apply();
        Toast.makeText(this, refs.size() + "개 항목을 스킵했습니다.", Toast.LENGTH_SHORT).show();
        showChecklistScreen();
    }

    private void addCompletedSection(LinearLayout root, ArrayList<ChecklistItemRef> refs) {
        ArrayList<ChecklistItemRef> completed = new ArrayList<>();
        for (ChecklistItemRef ref : refs) {
            if (isChecked(ref.itemKey)) {
                completed.add(ref);
            }
        }
        if (completed.size() == 0) {
            return;
        }

        TextView header = sectionHeader("[+] 완료한 항목 (" + completed.size() + ")");
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setVisibility(View.GONE);
        header.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean willOpen = content.getVisibility() != View.VISIBLE;
                content.setVisibility(willOpen ? View.VISIBLE : View.GONE);
                header.setText((willOpen ? "[-] " : "[+] ") + "완료한 항목 (" + completed.size() + ")");
            }
        });
        root.addView(header, matchWrap());
        for (ChecklistItemRef ref : completed) {
            addChecklistItem(content, ref, true);
        }
        root.addView(content, matchWrap());
    }

    private TextView sectionHeader(String text) {
        TextView header = new TextView(this);
        header.setText(text);
        header.setTextSize(18);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setTextColor(Color.rgb(31, 71, 44));
        header.setPadding(0, dp(18), 0, dp(7));
        return header;
    }

    private void addChecklistItem(LinearLayout root, ChecklistItemRef ref, boolean completed) {
        TextView item = new TextView(this);
        item.setText(ref.itemText);
        item.setTextSize(completed ? 14 : 16);
        item.setTextColor(completed ? Color.rgb(83, 93, 82) : Color.rgb(32, 39, 32));
        item.setPadding(0, dp(10), 0, dp(2));
        root.addView(item, matchWrap());

        addCheckAndIssueControls(root, ref, false);
    }

    private void addCheckAndIssueControls(LinearLayout root, final ChecklistItemRef ref, boolean focusCard) {
        CheckBox checked = new CheckBox(this);
        checked.setText("확인 완료");
        checked.setTextSize(focusCard ? 16 : 14);
        checked.setTextColor(Color.rgb(30, 58, 43));
        checked.setChecked(isChecked(ref.itemKey));
        checked.setPadding(0, 0, 0, dp(2));
        checked.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                CheckBox box = (CheckBox) v;
                prefs.edit()
                        .putString("checked|" + ref.itemKey, box.isChecked() ? "true" : "false")
                        .apply();
                showChecklistScreen();
            }
        });
        root.addView(checked, matchWrap());

        EditText issue = new EditText(this);
        issue.setHint("특이사항이 있으면 입력");
        issue.setText(issueText(ref.itemKey));
        issue.setTextSize(14);
        issue.setMinLines(focusCard ? 2 : 1);
        issue.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        issue.setPadding(dp(10), dp(4), dp(10), dp(4));
        issue.addTextChangedListener(new SimpleWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                prefs.edit().putString("issue|" + ref.itemKey, s.toString()).apply();
            }
        });
        root.addView(issue, matchWrap());
    }

    private ArrayList<ChecklistItemRef> checklistRefs(List<Group> groups, String role, String operation, String step) {
        ArrayList<ChecklistItemRef> refs = new ArrayList<>();
        for (Group group : groups) {
            for (int i = 0; i < group.items.length; i++) {
                refs.add(checklistRef(group.title, i, group.items[i], role, operation, step));
            }
        }
        return refs;
    }

    private ChecklistItemRef checklistRef(String groupTitle, int index, String text, String role, String operation, String step) {
        String itemKey = role + "|" + operation + "|" + step + "|" + groupTitle + "|" + index;
        return new ChecklistItemRef(groupTitle, index, (index + 1) + ". " + text, itemKey);
    }

    private ChecklistItemRef firstUnchecked(ArrayList<ChecklistItemRef> refs) {
        for (ChecklistItemRef ref : refs) {
            if (!isChecked(ref.itemKey)) {
                return ref;
            }
        }
        return null;
    }

    private int checkedCount(ArrayList<ChecklistItemRef> refs) {
        int count = 0;
        for (ChecklistItemRef ref : refs) {
            if (isChecked(ref.itemKey)) {
                count++;
            }
        }
        return count;
    }

    private boolean isChecked(String itemKey) {
        String checked = prefs.getString("checked|" + itemKey, "");
        if ("true".equals(checked)) {
            return true;
        }
        if ("false".equals(checked)) {
            return false;
        }
        return prefs.getString("status|" + itemKey, "").length() > 0;
    }

    private String issueText(String itemKey) {
        String issue = prefs.getString("issue|" + itemKey, "");
        if (issue.length() > 0) {
            return issue;
        }
        return prefs.getString("memo|" + itemKey, "");
    }

    private void addSaveButton(LinearLayout root) {
        Button save = optionButton("저장");
        styleButtonPrimary(save);
        save.setTextSize(18);
        save.setGravity(Gravity.CENTER);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveCurrentInspection();
            }
        });
        root.addView(save, buttonParams());

        Button fresh = optionButton("새로 작성");
        styleButtonSecondary(fresh);
        fresh.setTextSize(16);
        fresh.setGravity(Gravity.CENTER);
        fresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmStartNewInspection();
            }
        });
        root.addView(fresh, buttonParams());
    }

    private void confirmStartNewInspection() {
        new AlertDialog.Builder(this)
                .setTitle("새로 작성")
                .setMessage("현재 입력 중인 기록을 비우고 새 점검을 작성할까요? 저장된 파일은 삭제되지 않습니다.")
                .setNegativeButton("취소", null)
                .setPositiveButton("새로 작성", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        clearCurrentDraft();
                        Toast.makeText(MainActivity.this, "새 점검을 시작합니다.", Toast.LENGTH_SHORT).show();
                        showChecklistScreen();
                    }
                })
                .show();
    }

    private void clearCurrentDraft() {
        SharedPreferences.Editor editor = prefs.edit();
        clearDraft(editor, selectedRole, selectedOperation, selectedStep);
        editor.putString(draftKey("meta_date"), todayText());
        editor.apply();
    }

    private void clearDraft(SharedPreferences.Editor editor, String role, String operation, String step) {
        for (String metaKey : META_KEYS) {
            editor.remove(draftKey(role, operation, step, metaKey));
        }

        List<Group> groups = buildChecklistGroups(role, operation, step);
        for (Group group : groups) {
            for (int i = 0; i < group.items.length; i++) {
                String itemKey = role + "|" + operation + "|" + step + "|" + group.title + "|" + i;
                editor.remove("checked|" + itemKey);
                editor.remove("issue|" + itemKey);
                editor.remove("status|" + itemKey);
                editor.remove("memo|" + itemKey);
            }
        }
    }

    private void showSavedFilesScreen() {
        screen = 5;
        LinearLayout root = createScreen("저장 목록", "저장한 점검파일");
        addBackButton(root, "역할 선택으로 돌아가기", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showRoleScreen();
            }
        });

        final ArrayList<SavedInspectionFile> savedFiles = savedInspectionFiles();
        if (savedFiles.size() == 0) {
            TextView empty = new TextView(this);
            empty.setText("저장된 점검파일이 없습니다.");
            empty.setTextSize(16);
            empty.setTextColor(Color.rgb(83, 93, 82));
            empty.setPadding(0, dp(16), 0, dp(16));
            root.addView(empty, matchWrap());
            return;
        }

        TextView sortLabel = sectionHeader("정렬");
        sortLabel.setTextSize(16);
        root.addView(sortLabel, matchWrap());

        RadioGroup sortGroup = new RadioGroup(this);
        sortGroup.setOrientation(RadioGroup.HORIZONTAL);
        sortGroup.setPadding(0, 0, 0, dp(6));
        final int createdId = View.generateViewId();
        final int nameId = View.generateViewId();

        RadioButton created = new RadioButton(this);
        created.setId(createdId);
        created.setText("생성일자순");
        created.setTextSize(14);
        created.setTextColor(Color.rgb(50, 55, 50));
        created.setChecked(savedSortMode == SORT_CREATED);
        sortGroup.addView(created, new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1
        ));

        RadioButton name = new RadioButton(this);
        name.setId(nameId);
        name.setText("이름순");
        name.setTextSize(14);
        name.setTextColor(Color.rgb(50, 55, 50));
        name.setChecked(savedSortMode == SORT_NAME);
        sortGroup.addView(name, new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1
        ));
        sortGroup.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup group, int checkedId) {
                savedSortMode = checkedId == nameId ? SORT_NAME : SORT_CREATED;
                showSavedFilesScreen();
            }
        });
        root.addView(sortGroup, matchWrap());

        final ArrayList<CheckBox> fileChecks = new ArrayList<>();
        final CheckBox selectAll = new CheckBox(this);
        selectAll.setText("전체 선택");
        selectAll.setTextSize(15);
        selectAll.setTextColor(Color.rgb(30, 58, 43));
        selectAll.setPadding(0, dp(6), 0, dp(2));
        selectAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean checked = selectAll.isChecked();
                for (CheckBox check : fileChecks) {
                    check.setChecked(checked);
                }
            }
        });
        root.addView(selectAll, matchWrap());

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.CENTER_VERTICAL);

        Button exportPdf = optionButton("PDF 내보내기");
        styleButtonInfo(exportPdf);
        exportPdf.setTextSize(14);
        exportPdf.setGravity(Gravity.CENTER);
        exportPdf.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exportSelectedFilesToPdf(selectedFilesFrom(fileChecks));
            }
        });
        actionRow.addView(exportPdf, new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1
        ));

        Button delete = optionButton("선택 삭제");
        styleButtonDanger(delete);
        delete.setTextSize(14);
        delete.setGravity(Gravity.CENTER);
        delete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDeleteFiles(selectedFilesFrom(fileChecks));
            }
        });
        LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1
        );
        deleteParams.setMargins(dp(8), 0, 0, 0);
        actionRow.addView(delete, deleteParams);
        root.addView(actionRow, matchWrap());

        TextView listLabel = sectionHeader("파일");
        listLabel.setTextSize(16);
        root.addView(listLabel, matchWrap());

        for (final SavedInspectionFile saved : savedFiles) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(3), 0, dp(3));

            final CheckBox check = new CheckBox(this);
            check.setTag(saved.file.getAbsolutePath());
            check.setText(saved.displayName + "\n" + saved.summary);
            check.setTextSize(13);
            check.setTextColor(Color.rgb(32, 39, 32));
            check.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    updateSelectAll(selectAll, fileChecks);
                }
            });
            fileChecks.add(check);
            row.addView(check, new LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1
            ));

            Button open = optionButton("열기");
            styleButtonInfo(open);
            open.setTextSize(13);
            open.setGravity(Gravity.CENTER);
            open.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    loadInspection(saved.file);
                }
            });
            LinearLayout.LayoutParams openParams = new LinearLayout.LayoutParams(
                    dp(72),
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            openParams.setMargins(dp(6), 0, 0, 0);
            row.addView(open, openParams);
            root.addView(row, matchWrap());
        }
    }

    private void updateSelectAll(CheckBox selectAll, ArrayList<CheckBox> fileChecks) {
        boolean allChecked = fileChecks.size() > 0;
        for (CheckBox check : fileChecks) {
            if (!check.isChecked()) {
                allChecked = false;
                break;
            }
        }
        selectAll.setChecked(allChecked);
    }

    private ArrayList<File> selectedFilesFrom(ArrayList<CheckBox> fileChecks) {
        ArrayList<File> files = new ArrayList<>();
        for (CheckBox check : fileChecks) {
            if (check.isChecked() && check.getTag() instanceof String) {
                File file = new File((String) check.getTag());
                if (file.exists() && file.getName().endsWith(".txt")) {
                    files.add(file);
                }
            }
        }
        return files;
    }

    private void confirmDeleteFiles(final ArrayList<File> files) {
        if (files.size() == 0) {
            Toast.makeText(this, "삭제할 파일을 선택하세요.", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("선택 파일 삭제")
                .setMessage(files.size() + "개 저장파일을 삭제할까요?")
                .setNegativeButton("취소", null)
                .setPositiveButton("삭제", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        int deleted = 0;
                        for (File file : files) {
                            if (file.exists() && file.delete()) {
                                deleted++;
                            }
                        }
                        Toast.makeText(MainActivity.this, deleted + "개 파일을 삭제했습니다.", Toast.LENGTH_SHORT).show();
                        showSavedFilesScreen();
                    }
                })
                .show();
    }

    private void exportSelectedFilesToPdf(ArrayList<File> files) {
        if (files.size() == 0) {
            Toast.makeText(this, "PDF로 내보낼 파일을 선택하세요.", Toast.LENGTH_SHORT).show();
            return;
        }
        pendingPdfFilePaths.clear();
        for (File file : files) {
            pendingPdfFilePaths.add(file.getAbsolutePath());
        }
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/pdf");
        intent.putExtra(Intent.EXTRA_TITLE, buildExportPdfFileName(files));
        try {
            startActivityForResult(intent, REQUEST_CREATE_PDF);
        } catch (Exception e) {
            Toast.makeText(this, "PDF 저장 화면을 열 수 없습니다: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private ArrayList<SavedInspectionFile> savedInspectionFiles() {
        ArrayList<SavedInspectionFile> savedFiles = new ArrayList<>();
        File[] files = savedDir().listFiles();
        if (files == null) {
            return savedFiles;
        }
        for (File file : files) {
            if (file.isFile() && file.getName().endsWith(".txt")) {
                savedFiles.add(savedInspectionFile(file));
            }
        }
        Collections.sort(savedFiles, new Comparator<SavedInspectionFile>() {
            @Override
            public int compare(SavedInspectionFile a, SavedInspectionFile b) {
                if (savedSortMode == SORT_NAME) {
                    return a.displayName.compareToIgnoreCase(b.displayName);
                }
                return Long.compare(b.createdMillis, a.createdMillis);
            }
        });
        return savedFiles;
    }

    private SavedInspectionFile savedInspectionFile(File file) {
        String displayName = file.getName().replace(".txt", "");
        String savedAt = "";
        String summary = "저장 정보 확인 필요";
        try {
            InspectionRecord record = readInspectionRecord(file);
            if (record.savedAt.length() > 0) {
                savedAt = record.savedAt;
            }
            String role = valueOrDash(record.role);
            String operation = valueOrDash(record.operation);
            String step = valueOrDash(record.step);
            summary = valueOrDash(savedAt) + " / " + role + " / " + operation + " / " + step;
        } catch (Exception ignored) {
        }
        if (savedAt.length() == 0) {
            savedAt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.KOREA).format(new Date(file.lastModified()));
        }
        return new SavedInspectionFile(file, displayName, summary, savedAtMillis(savedAt, file.lastModified()));
    }

    private long savedAtMillis(String savedAt, long fallback) {
        try {
            Date date = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.KOREA).parse(savedAt);
            if (date != null) {
                return date.getTime();
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    private String buildExportPdfFileName(ArrayList<File> files) {
        String time = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.KOREA).format(new Date());
        if (files.size() == 1) {
            return files.get(0).getName().replace(".txt", "") + ".pdf";
        }
        return "선택한_점검파일_" + time + ".pdf";
    }

    private InspectionRecord readInspectionRecord(File file) throws Exception {
        InspectionRecord record = new InspectionRecord(file);
        BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
        String line;
        while ((line = reader.readLine()) != null) {
            int idx = line.indexOf('=');
            if (idx < 0) {
                continue;
            }
            String key = line.substring(0, idx);
            String value = decode(line.substring(idx + 1));
            record.values.put(key, value);
            if ("role".equals(key)) {
                record.role = value;
            } else if ("operation".equals(key)) {
                record.operation = value;
            } else if ("step".equals(key)) {
                record.step = value;
            } else if ("saved_at".equals(key)) {
                record.savedAt = value;
            }
        }
        reader.close();
        return record;
    }

    private void writeInspectionsPdf(List<File> files, OutputStream output) throws Exception {
        PdfPageWriter writer = new PdfPageWriter();
        for (int i = 0; i < files.size(); i++) {
            if (i > 0) {
                writer.addPageBreak();
            }
            InspectionRecord record = readInspectionRecord(files.get(i));
            writer.addTitle(files.get(i).getName().replace(".txt", ""));
            writer.addKeyValue("저장일", valueOrDash(record.savedAt));
            writer.addKeyValue("역할", valueOrDash(record.role));
            writer.addKeyValue("작업종", valueOrDash(record.operation));
            writer.addKeyValue("점검범위", valueOrDash(record.step));
            writer.addKeyValue("사업명", valueOrDash(record.values.get("meta_project")));
            writer.addKeyValue("위치 / 임반", valueOrDash(record.values.get("meta_location")));
            writer.addKeyValue("면적", valueOrDash(record.values.get("meta_area")));
            writer.addKeyValue("점검자", valueOrDash(record.values.get("meta_inspector")));
            writer.addKeyValue("점검일", valueOrDash(record.values.get("meta_date")));
            writer.addKeyValue("비고", valueOrDash(record.values.get("meta_note")));
            writer.addSpacer();

            if (record.role.length() == 0 || record.operation.length() == 0 || record.step.length() == 0) {
                writer.addBody("저장파일 형식이 올바르지 않아 체크 항목을 표시할 수 없습니다.", 0);
                continue;
            }

            List<Group> groups = buildChecklistGroups(record.role, record.operation, record.step);
            for (Group group : groups) {
                writer.addSection(group.title);
                for (int itemIndex = 0; itemIndex < group.items.length; itemIndex++) {
                    String itemKey = record.role + "|" + record.operation + "|" + record.step + "|" + group.title + "|" + itemIndex;
                    String issue = recordIssueText(record, itemKey);
                    writer.addBody((itemIndex + 1) + ". " + group.items[itemIndex], 0);
                    writer.addBody("확인: " + (recordIsChecked(record, itemKey) ? "완료" : "미확인"), 16);
                    if (issue.length() > 0) {
                        writer.addBody("특이사항: " + issue, 16);
                    }
                    writer.addSpacerSmall();
                }
            }
        }
        writer.finish(output);
    }

    private String valueOrDash(String value) {
        if (value == null || value.trim().length() == 0) {
            return "-";
        }
        return value.trim();
    }

    private boolean recordIsChecked(InspectionRecord record, String itemKey) {
        String checked = record.values.get("checked|" + itemKey);
        if ("true".equals(checked)) {
            return true;
        }
        if ("false".equals(checked)) {
            return false;
        }
        String status = record.values.get("status|" + itemKey);
        return status != null && status.length() > 0;
    }

    private String recordIssueText(InspectionRecord record, String itemKey) {
        String issue = record.values.get("issue|" + itemKey);
        if (issue != null && issue.trim().length() > 0) {
            return issue.trim();
        }
        String memo = record.values.get("memo|" + itemKey);
        if (memo != null && memo.trim().length() > 0) {
            return memo.trim();
        }
        return "";
    }

    private void saveCurrentInspection() {
        try {
            List<Group> groups = buildChecklistGroups(selectedRole, selectedOperation, selectedStep);
            String fileName = buildSaveFileName();
            File file = new File(savedDir(), fileName);
            OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(file), "UTF-8");
            writeLine(writer, "role", selectedRole);
            writeLine(writer, "operation", selectedOperation);
            writeLine(writer, "step", selectedStep);
            writeLine(writer, "app_version", APP_VERSION);
            writeLine(writer, "saved_at", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.KOREA).format(new Date()));
            writeLine(writer, "meta_project", draftValue("meta_project"));
            writeLine(writer, "meta_location", draftValue("meta_location"));
            writeLine(writer, "meta_area", draftValue("meta_area"));
            writeLine(writer, "meta_inspector", draftValue("meta_inspector"));
            writeLine(writer, "meta_date", draftValue("meta_date"));
            writeLine(writer, "meta_note", draftValue("meta_note"));

            for (Group group : groups) {
                for (int i = 0; i < group.items.length; i++) {
                    String itemKey = selectedRole + "|" + selectedOperation + "|" + selectedStep + "|" + group.title + "|" + i;
                    writeLine(writer, "checked|" + itemKey, isChecked(itemKey) ? "true" : "false");
                    writeLine(writer, "issue|" + itemKey, issueText(itemKey));
                }
            }
            writer.close();
            Toast.makeText(this, "저장 완료: " + file.getName().replace(".txt", ""), Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "저장 실패: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void loadInspection(File file) {
        try {
            InspectionRecord record = readInspectionRecord(file);
            if (record.role.length() == 0 || record.operation.length() == 0 || record.step.length() == 0) {
                Toast.makeText(this, "저장파일 형식이 올바르지 않습니다.", Toast.LENGTH_LONG).show();
                return;
            }
            SharedPreferences.Editor editor = prefs.edit();
            clearDraft(editor, record.role, record.operation, record.step);
            for (Map.Entry<String, String> entry : record.values.entrySet()) {
                String key = entry.getKey();
                String value = entry.getValue();
                if (key.startsWith("meta_")) {
                    editor.putString(draftKey(record.role, record.operation, record.step, key), value);
                } else if (key.startsWith("status|") || key.startsWith("memo|")
                        || key.startsWith("checked|") || key.startsWith("issue|")) {
                    editor.putString(key, value);
                }
            }
            editor.apply();
            selectedRole = record.role;
            selectedOperation = record.operation;
            selectedStep = record.step;
            Toast.makeText(this, "불러오기 완료", Toast.LENGTH_SHORT).show();
            showChecklistScreen();
        } catch (Exception e) {
            Toast.makeText(this, "불러오기 실패: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private File savedDir() {
        File dir = new File(getFilesDir(), "saved_inspections");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    private String buildSaveFileName() {
        String location = draftValue("meta_location", "위치미기재");
        String date = draftValue("meta_date");
        if (date.length() == 0) {
            date = new SimpleDateFormat("yyyy-MM-dd", Locale.KOREA).format(new Date());
        }
        String project = draftValue("meta_project", "사업명미기재");
        String time = new SimpleDateFormat("HHmmss", Locale.KOREA).format(new Date());
        String raw = location + "_" + date + "_" + project + "_" + selectedRole + "_" + selectedOperation + "_" + selectedStep + "_" + time;
        return sanitizeFileName(raw) + ".txt";
    }

    private String sanitizeFileName(String text) {
        String safe = text.replaceAll("[\\\\/:*?\"<>|]", "_").replaceAll("\\s+", "_");
        if (safe.length() > 120) {
            safe = safe.substring(0, 120);
        }
        return safe;
    }

    private void writeLine(OutputStreamWriter writer, String key, String value) throws Exception {
        writer.write(key + "=" + encode(value) + "\n");
    }

    private String encode(String value) throws Exception {
        return URLEncoder.encode(value == null ? "" : value, "UTF-8");
    }

    private String decode(String value) throws Exception {
        return URLDecoder.decode(value == null ? "" : value, "UTF-8");
    }

    private String[] stepsForRole(String role) {
        if ("공무원".equals(role)) {
            return new String[]{
                    "계획수립", "대상지예산검토", "이해관계자 민원", "설계도서검토",
                    "현장경계검증", "수량단가검토", "안전환경검토", "준공검사"
            };
        }
        if ("설계자".equals(role)) {
            return new String[]{"기초자료 반영", "사업유형별 설계", "작업방법·장비", "산물처리", "안전관리", "수량·도면"};
        }
        if ("감독관".equals(role)) {
            return new String[]{"설계도서 검토", "현장·경계 검증", "수량·단가 검토", "안전·환경 검토", "준공검사"};
        }
        if ("사업시행자".equals(role)) {
            return new String[]{"착수 전", "경계표시", "인력·장비", "작업 표준", "산물처리", "안전관리", "기록관리", "완료·준공"};
        }
        return new String[]{"계약·설계도서 검토", "공종별 품질 확인", "안전·공정 점검", "설계변경", "최종 검수"};
    }

    private String compactStep(String step) {
        if (step == null) {
            return "";
        }
        return step.replace(" ", "").replace("·", "");
    }

    private boolean isSupervisorStep(String step) {
        String compact = compactStep(step);
        return "설계도서검토".equals(compact)
                || "현장경계검증".equals(compact)
                || "수량단가검토".equals(compact)
                || "안전환경검토".equals(compact)
                || "준공검사".equals(compact);
    }

    private List<Group> buildChecklistGroups(String role, String operation, String step) {
        ArrayList<Group> groups = new ArrayList<>();
        if (STEP_ALL.equals(step)) {
            addAllStepGroups(groups, role, operation);
        } else {
            addRoleStepGroups(groups, role, operation, step);
            addHtmlGapGroups(groups, role, operation, step);
        }

        return groups;
    }

    private void addRoleStepGroups(List<Group> groups, String role, String operation, String step) {
        if ("공무원".equals(role)) {
            addPublicOfficerGroups(groups, operation, step);
        } else if ("설계자".equals(role)) {
            addDesignerGroups(groups, operation, step);
        } else if ("감독관".equals(role)) {
            addSupervisorGroups(groups, operation, step);
        } else if ("사업시행자".equals(role)) {
            addContractorGroups(groups, operation, step);
        } else if ("감리자".equals(role)) {
            addInspectorGroups(groups, operation, step);
        }
    }

    private void addAllStepGroups(List<Group> groups, String role, String operation) {
        for (String step : stepsForRole(role)) {
            ArrayList<Group> stepGroups = new ArrayList<>();
            addRoleStepGroups(stepGroups, role, operation, step);
            addHtmlGapGroups(stepGroups, role, operation, step);
            for (Group group : stepGroups) {
                groups.add(new Group(step + " - " + group.title, group.items));
            }
        }
    }

    private void addPublicOfficerGroups(List<Group> groups, String operation, String step) {
        String compact = compactStep(step);
        if ("계획수립".equals(compact)) {
            groups.add(new Group("사업 목적 및 필요성",
                    "산림기능과 사업목표가 일치하는가",
                    "선택한 작업종이 대상지 생육단계와 현장 문제에 적합한가",
                    "사업 미실시에 따른 생장저하, 재해위험, 민원 가능성을 검토했는가",
                    "사업시기와 기상조건이 작업 목적에 맞는가"));
            groups.add(operationPlanGroup(operation));
        } else if ("대상지예산검토".equals(compact)) {
            groups.add(new Group("사업면적 및 위치",
                    "행정구역, 지번·산번, 필지 경계, 소유구분을 확인했는가",
                    "지적도, 임야도, GIS, 현장 실측 면적의 차이를 검토했는가",
                    "암반, 절벽, 습지, 보호구역 등 제외구역을 반영했는가",
                    "임도, 작업임도, 마을길, 비상차량 진입 가능성을 검토했는가",
                    "인접 사업, 임도공사, 사방사업, 재해복구사업과 중복되지 않는가"));
            groups.add(new Group("예산 편성 및 단가",
                    "표준단가, 노임단가, 장비단가, 최근 유사사업 계약단가를 확인했는가",
                    "작업강도, 경사, 밀도, 접근성, 위험도에 따른 공수를 반영했는가",
                    "공종별 단가와 물량을 분리했는가",
                    "급경사지, 원거리, 임도 부재 등 추가비용 요인을 검토했는가",
                    "국비·지방비·자부담 등 재원 구조와 보조기준을 확인했는가"));
        } else if ("이해관계자민원".equals(compact)) {
            groups.add(new Group("이해관계자 의견 수렴",
                    "산주 연락처, 소유권, 동의서, 요구사항을 확인했는가",
                    "이장, 주민대표, 생활권 인접 주민에게 작업시기와 안전대책을 안내했는가",
                    "지자체, 산림조합, 소방서, 한전·통신사, 보호구역 관리기관 협의 필요성을 검토했는가",
                    "회의록, 면담기록, 공문 회신, 사진, GIS 민원구역 표시를 남겼는가",
                    "민원 가능 구간과 미협의·반대 구역에 대한 대응계획이 있는가"));
        } else if (isSupervisorStep(step)) {
            addSupervisorGroups(groups, operation, step);
        } else if ("준공사후관리".equals(compact)) {
            groups.add(new Group("준공·사후관리",
                    "사업 전·후 사진, GPS 폴리곤, 생장지표 조사 계획이 있는가",
                    "반복관리 필요 여부와 사후관리 시점을 정했는가",
                    "산불연료, 산사태, 토사유출, 위험목 등 재해요인을 사후 점검하는가",
                    "병해충, 덩굴류, 외래식물 재확산 여부를 점검하는가",
                    "모니터링 결과를 다음 연도 사업선정, 단가, 공수, 작업방법 개선에 반영하는가",
                    "사업계획서, 설계서, 감리일지, 완료보고서, 민원처리내역을 이력관리하는가"));
            groups.add(operationMaterialGroup(operation));
        }
    }

    private void addDesignerGroups(List<Group> groups, String operation, String step) {
        if ("기초자료 반영".equals(step)) {
            groups.add(new Group("사업대상지 기초자료",
                    "행정구역, 지번·산번, 소유구분을 설계도서에 정확히 반영했는가",
                    "임상도, 임분구조도, 경사도, 사면향, 표고, 토양도, 배수도, 토심 자료를 반영했는가",
                    "산불취약지도, 산사태위험지도, 보호지역 중첩 여부를 확인했는가",
                    "수종, 수령, 잔존본수, 하층식생, 덩굴류, 고사목, 병해충 피해를 현장조사했는가",
                    "임도, 마을길, 작업로, 집재로, 생활권 인접구역을 현장 확인했는가"));
        } else if ("사업유형별 설계".equals(step)) {
            groups.add(new Group("전체 공통 설계 적합성",
                    "사업유형 선정이 임분 상태, 생육단계, 조림 이력과 일치하는가",
                    "현장 경사도, 지형, 식생, 토양조건과 공법이 일치하는가",
                    "제외구역, 접근성, 안전관리 요구사항, 재해취약지를 반영했는가",
                    "설계공정과 사업기간이 계절·기상 조건과 부합하는가",
                    "시방서, 도면, 내역서가 서로 일치하는가"));
            groups.add(operationDesignGroup(operation));
            addStandardPlotIfRelevant(groups, operation);
            addSelectionIfRelevant(groups, operation);
            addPruningDetailIfRelevant(groups, operation);
        } else if ("작업방법·장비".equals(step)) {
            groups.add(new Group("작업방법 및 장비선정",
                    "산림기술기준, 숲가꾸기 시행지침, 지속가능한 산림자원 관리지침을 적용했는가",
                    "완경사, 중경사, 급경사, 암반, 절벽, 습지 등 지형별 공법을 구분했는가",
                    "예초기, 전정가위, 톱 등 소형장비 적용이 적정한가",
                    "체인톱, 파쇄기, 집재기, 굴삭기, 하베스터, 포워더 투입 필요성과 가능구간을 구분했는가",
                    "장비 진입로, 회차 공간, 진입 불가구간 대체공법을 반영했는가",
                    "체인톱·예초기 안전거리, 산불위험, 하천·습지 장비 제한, 생활권 저소음 공법을 검토했는가"));
            groups.add(operationExecutionGroup(operation));
        } else if ("산물처리".equals(step)) {
            groups.add(new Group("산물처리 및 활용계획",
                    "집재, 집적, 현장파쇄, 반출, 임내 잔존 허용 기준을 설계에 반영했는가",
                    "임의 소각, 하천·절개부 투기 금지를 반영했는가",
                    "바이오매스, 용재, 펄프재, 칩재 등 활용 가능성을 검토했는가",
                    "임도, 집재로, 운재거리, 차량 접근 가능성을 검토했는가",
                    "집재장 위치의 작업효율과 안전성을 평가했는가",
                    "파쇄기, 집재기, 소형장비, 인력작업 구간을 내역에 반영했는가"));
            groups.add(operationMaterialGroup(operation));
        } else if ("안전관리".equals(step)) {
            groups.add(new Group("안전관리 계획 반영",
                    "작업종별 안전조치와 공정별 위험요인을 설계에 반영했는가",
                    "급경사지, 암반지, 절벽, 위험목, 낙석, 생활권, 등산로, 전선·통신선을 조사했는가",
                    "위험구역과 제한구역을 도면에 명확히 표시했는가",
                    "시방서에 안전절차, 금지사항, 보호구 착용 기준을 명시했는가",
                    "내역서에 안전시설, 표지, 교육비, 장비 안전점검, 통제비용을 반영했는가"));
        } else {
            groups.add(new Group("예산내역 및 수량 산출",
                    "면적, 본수, 작업량, 표준단가, 노임단가, 장비단가 출처를 명시했는가",
                    "작업공법별 산출근거를 분리했는가",
                    "GIS, 지적도, 도면, 현장 실측이 일치하는가",
                    "본수, m2, m3, ha, 시간 등 단위별 산정 방식이 명확한가",
                    "기능인, 예초인, 톱소지자, 장비 가동시간, 부대인력 공수가 현실적인가"));
            groups.add(new Group("도면·설계도서 명확성",
                    "표지, 목차, 일반사항, 위치도, 배치도, 구획도, 범례, 축척, 좌표체계를 포함했는가",
                    "사업구역, 제외구역, 위험구역, 공종별 작업구역이 명확히 표시되어 있는가",
                    "작업방향, 벌도방향, 장비 진입 가능구간, 집재장 위치를 필요한 경우 표시했는가",
                    "도면의 면적·공법과 내역서·시방서가 일치하는가",
                    "선 굵기, 색상, 패턴, 라벨, 범례, 해상도가 명확한가"));
            addStandardPlotIfRelevant(groups, operation);
        }
    }

    private void addSupervisorGroups(List<Group> groups, String operation, String step) {
        String compact = compactStep(step);
        if ("설계도서검토".equals(compact)) {
            groups.add(new Group("설계도서 구성 적정성",
                    "표지, 총괄, 설계설명서, 도면, 내역, 시방서가 모두 포함되어 있는가",
                    "작성 연도, 버전, 수정 이력이 명확한가",
                    "축척, 기호, 범례, 방향, 좌표체계가 통일되어 있는가",
                    "도면, 설명서, 내역서 간 누락·중복·불일치가 없는가"));
            groups.add(operationDesignGroup(operation));
        } else if ("현장경계검증".equals(compact)) {
            groups.add(new Group("사업구역 및 현장 반영 검증",
                    "도면상의 사업구역 경계가 지적도, 임야도, GIS 자료와 일치하는가",
                    "제외구역이 명확히 표기되어 있는가",
                    "현장 수종, 밀도, 지형과 도면의 경계·면적이 실제와 부합하는가",
                    "현장조사 사진, 본수, 밀도, 경사 자료가 설계도서에 반영되어 있는가",
                    "공종별 구역과 작업방법이 도면·시방서에 일관되게 표시되어 있는가"));
            groups.add(operationExecutionGroup(operation));
            addStandardPlotIfRelevant(groups, operation);
        } else if ("수량단가검토".equals(compact)) {
            groups.add(new Group("내역서·수량·단가",
                    "도면의 면적·물량과 내역서의 산출수량이 일치하는가",
                    "도면상의 공종과 내역서 공종이 일치하는가",
                    "단가 적용이 현행 기준과 일치하는가",
                    "면적, 본수, 작업량 산출근거가 합리적이고 문서화되어 있는가",
                    "지형·난이도 보정과 인력·장비 공수가 과다·과소 산정되지 않았는가"));
        } else if ("안전환경검토".equals(compact)) {
            groups.add(new Group("위험구역 및 안전·환경",
                    "급경사지, 암반지, 낙석우려지, 생활권, 전선, 등산로, 산불위험구역이 표시되어 있는가",
                    "안전시설, 표지판, 펜스, 통제선이 설계도서에 반영되어 있는가",
                    "보호종, 하천, 습지, 완충대, 침식 우려구간 보전공법을 반영했는가",
                    "산물 발생량, 처리방식, 집적지, 파쇄지, 반출경로가 현실적인가",
                    "산림기술기준, 시행지침, 산지관리법, 산림보호법 등 관련 법령을 준수하는가"));
            groups.add(operationMaterialGroup(operation));
        } else if ("준공검사".equals(compact)) {
            groups.add(new Group("준공검사",
                    "설계도면과 실제 작업구역이 일치하는가",
                    "미시공, 누락, 과시공, 불필요한 제거가 없는가",
                    "작업품질, 산물처리, 환경보전, 안전시설 정리 상태가 기준에 맞는가",
                    "작업 전·후 사진, GPS 기록, 작업일지, 준공도면, 정산자료가 완비되었는가",
                    "감리·감독 지적사항과 시정조치가 완료되었는가"));
            groups.add(operationQualityGroup(operation));
        }
    }

    private void addContractorGroups(List<Group> groups, String operation, String step) {
        if ("착수 전".equals(step)) {
            groups.add(new Group("착수 전 사전검토",
                    "최신 설계도면, 사업구역, 구획, 경계, 공종, 면적, 작업방법을 확보했는가",
                    "제외구역, 위험구역, 경사, 임상, 밀도를 현장에서 재확인했는가",
                    "임도, 작업임도, 마을길, 장비 진입, 산물 이동·반출 경로를 확인했는가",
                    "산주, 이장, 주민 협의사항과 생활권 안전대책을 숙지했는가",
                    "착수계, 보험, 계약서, 특수조건, 합동점검, 기술자 배치 기준을 충족했는가",
                    "작업일지, 사진기록, GPS 기록, 시공 전·후 사진 계획을 준비했는가"));
            groups.add(operationPlanGroup(operation));
        } else if ("경계표시".equals(step)) {
            groups.add(new Group("작업구역 경계표시",
                    "최신 배치도, 구획도, 좌표도와 경계 좌표가 일치하는가",
                    "경계지점을 현장에서 직접 확인하고 GPS 또는 앱으로 검정했는가",
                    "구역별 공종 경계를 명확히 파악했는가",
                    "경계 테이프 색상, 이격거리 5~15m, 높이 1.5m 내외, 고정상태가 적정한가",
                    "노후, 파손, 가림, 탈락 시 보수 계획이 있는가",
                    "말뚝·로프 설치 시 주민·등산객 안전을 확보했는가"));
        } else if ("인력·장비".equals(step)) {
            groups.add(new Group("작업인력 및 장비 투입",
                    "공종별 필요한 인력 기준을 충족했는가",
                    "체인톱, 예초기, 고소작업 등 기능등급과 숙련도를 확인했는가",
                    "신규·미숙련 인력 배치 시 현장교육 계획이 있는가",
                    "예초기, 체인톱, 파쇄기, 운반차량 등 필수 장비를 확보했는가",
                    "장비 날, 줄, 오일, 연료, 예비장비를 점검했는가",
                    "작업자 동선과 장비 동선을 분리하고 비상 진입동선을 확보했는가",
                    "인력배치표, 장비투입계획표, 일일 작업량 목표, 안전 브리핑 기록을 유지했는가"));
        } else if ("작업 표준".equals(step)) {
            groups.add(new Group("작업 표준 준수",
                    "숲가꾸기 시행지침, 산림기술기준, 설계도면, 시방서 기준을 준수했는가",
                    "작업구역 경계 내에서만 작업하고 제외구역을 작업하지 않았는가",
                    "작업자 간 최소 안전거리를 확보했는가",
                    "수작업·기계작업 구분과 작업 순서를 준수했는가",
                    "벌도 방향을 설정하고 잔존목 손상을 최소화했는가"));
            groups.add(operationExecutionGroup(operation));
            addPruningDetailIfRelevant(groups, operation);
            addSelectionIfRelevant(groups, operation);
        } else if ("산물처리".equals(step)) {
            groups.add(new Group("임목 및 산물 처리",
                    "산물 집적 위치가 설계 기준과 일치하는가",
                    "반출, 파쇄, 현장 집적 등 처리방식을 준수했는가",
                    "벌채목, 가지, 파쇄물이 하천·도로로 유입되지 않도록 조치했는가",
                    "산불 위험을 높이는 잔재물을 방치하지 않았는가",
                    "설계 산출량 대비 실제 발생 산물량을 확인했는가",
                    "파쇄기 안전거리와 파쇄물 균등 살포를 확인했는가",
                    "주택, 농경지, 등산로 주변 산물 반출 안전과 민원 대응을 했는가"));
            groups.add(operationMaterialGroup(operation));
        } else if ("안전관리".equals(step)) {
            groups.add(new Group("작업 안전관리",
                    "안전관리계획서, 비상대응, 역할분담을 준비했는가",
                    "작업책임자와 안전담당자를 배치했는가",
                    "예초기, 체인톱, 고소, 기계작업 안전교육과 일일 TBM을 실시했는가",
                    "산주, 지자체, 119, 경찰 등 비상연락망을 게시했는가",
                    "안전모, 보호안경, 보안면, 방진마스크 등 보호구를 착용했는가",
                    "급경사지·암반지 보조인력, 등산로·마을길 통제, 고소·장비 안전장치를 확보했는가",
                    "건조주의보, 강풍, 호우, 산불조심기간의 작업중지 기준을 이행했는가"));
        } else if ("기록관리".equals(step)) {
            groups.add(new Group("작업일지 및 기록관리",
                    "일일 작업일지를 작성했는가",
                    "작업 전·후 비교 사진을 공종별·구간별로 촬영했는가",
                    "GPS 기반 작업구역, 작업량, 집재로, 산물처리 위치를 기록했는가",
                    "공종별 작업 진행률을 보고했는가",
                    "문제 발생 시 감리자와 감독관에게 즉시 보고했는가",
                    "지적사항 처리계획과 완료사진을 남겼는가"));
        } else {
            groups.add(new Group("작업 완료 및 준공 대응",
                    "설계도면과 작업구역이 일치하고 미시공·과시공이 없는가",
                    "하층식생, 보호종, 자생식생 훼손이 없는가",
                    "잔재물, 파쇄물 두께 3~5cm, 하천·습지·도로 유입, 집적지 정리를 확인했는가",
                    "안전시설 철거, 위험목 제거, 장비·자재 잔존, 통행로 안전을 확인했는가",
                    "쓰레기, 부자재, 연료용기, 장비 흔적, 작업로 방해요소를 제거했는가",
                    "계약서, 착수계, 보험, 작업일지, GPS 기록, 사진, 산물처리 내역, 준공보고서, 준공도면을 준비했는가"));
            groups.add(operationQualityGroup(operation));
        }
    }

    private void addInspectorGroups(List<Group> groups, String operation, String step) {
        if ("계약·설계도서 검토".equals(step)) {
            groups.add(new Group("계약·설계도서 적정성",
                    "사업구역, 경계, 면적, 축척, 좌표, 범례, 구간 구분이 명확한가",
                    "현장 경사, 능선, 계류부, 위험구역, 보호종, 등산로가 도면과 일치하는가",
                    "공종별 구간이 명확한가",
                    "도면, 시방서, 내역서 간 충돌·누락·중복이 없는가",
                    "면적, 본수, 간벌량, 작업량 산출근거가 명확한가",
                    "단가 적용이 현행 기준과 계약금액에 부합하는가",
                    "설계변경 발생 가능 구간이 표시되어 있는가"));
            groups.add(operationDesignGroup(operation));
        } else if ("공종별 품질 확인".equals(step)) {
            groups.add(new Group("전 공종 공통 품질",
                    "공종별 표준과 산림기술기준을 준수했는가",
                    "공종 구간이 정확히 이행되었는가",
                    "작업구역 경계 내에서만 작업했는가",
                    "과시공 또는 미시공이 없는가",
                    "잔존목 손상과 지형·토양 훼손을 최소화했는가",
                    "작업 흔적, 쓰레기, 부자재, 경관 훼손이 정리되었는가"));
            groups.add(operationQualityGroup(operation));
            addStandardPlotIfRelevant(groups, operation);
            addSelectionIfRelevant(groups, operation);
            addPruningDetailIfRelevant(groups, operation);
        } else if ("안전·공정 점검".equals(step)) {
            groups.add(new Group("작업 안전관리 점검",
                    "안전관리계획서, 책임자, 현장대리인, TBM, 교육이력, 비상연락망을 확인했는가",
                    "예초기, 체인톱, 파쇄기 등 동력장비 안전기준을 준수하는가",
                    "작업자 간 안전거리, 고소·급경사지 작업 안전, 주민·등산객 보호 조치가 유지되는가",
                    "건조주의보, 강풍주의보, 산불조심기간, 호우·폭설 시 작업중지 기준을 이행하는가",
                    "화재진압 장비와 소화기를 비치했는가"));
            groups.add(new Group("공정 및 일정 관리",
                    "일일 작업량과 공종별 누적 진척률이 보고자료와 일치하는가",
                    "일정 지연 또는 미시공 구간이 있는가",
                    "지연 시 보완계획, 추가 인력·장비, 변경 공정표를 제출했는가",
                    "작업량 증감, 산물처리 방식 변경, 공종 변경이 공정표와 내역서에 반영되었는가"));
        } else if ("설계변경".equals(step)) {
            groups.add(new Group("설계변경 요인",
                    "지형, 경사, 암반, 수종, 밀도, 경급이 설계와 다른가",
                    "산사태, 고사, 풍해, 보호종, 습지, 산불취약지, 주민민원, 안전위험구역이 새로 발견되었는가",
                    "공종, 작업량, 산물처리 방식, 집재·운반 공법 변경이 필요한가",
                    "현장사진, GPS, 도면 비교, GIS 자료, 재해 근거, 민원·협의 기록을 확보했는가",
                    "사업시행자 요청, 감리자 검토의견, 감독관 승인, 도면·내역·시방서 동시 수정을 이행했는가",
                    "변경 공법의 품질, 안전, 환경, 예산, 공정 영향을 재검토했는가"));
            groups.add(operationDesignChangeGroup(operation));
        } else {
            groups.add(new Group("최종 검수 및 성과평가",
                    "감리일지, 감리보고서, 작업 전·후 사진, GPS 기록, 산물처리 기록, 운반전표가 완결되었는가",
                    "공종별 종합품질을 우수·양호·보통·미흡 등급으로 평가했는가",
                    "안전관리 수준, 일정 준수율, 예산 집행 효율성을 평가했는가",
                    "환경보전, 산불예방, 경관관리 등 사업목표 달성 정도를 평가했는가",
                    "시정·개선 필요 구간과 차기 연도 반영사항을 제안했는가"));
            groups.add(operationQualityGroup(operation));
        }
    }

    private void addHtmlGapGroups(List<Group> groups, String role, String operation, String step) {
        String compact = compactStep(step);
        boolean designStep = step.contains("설계") || step.contains("기초자료") || step.contains("수량·도면")
                || step.contains("수량·단가") || step.contains("계약·설계도서")
                || compact.contains("수량도면") || compact.contains("수량단가")
                || compact.contains("계약설계도서");
        boolean executionStep = step.contains("작업") || step.contains("품질") || step.contains("준공")
                || step.contains("최종") || step.contains("완료") || step.contains("기록관리")
                || step.contains("안전·공정") || step.contains("현장·경계")
                || compact.contains("현장경계") || compact.contains("안전환경");

        if ("조림사업".equals(operation)) {
            if (designStep) {
                groups.add(new Group("HTML 보강 - 조림 설계 누락점",
                        "묘목수급계획서에 묘목 규격, 수량, 공급처가 명시되어 있는가",
                        "조림 적지 판정과 임지적성급 I~II 등급 해당 여부를 검토했는가",
                        "기계조림 30도 이하, 인력조림 45도 이하 등 경사 기준을 검토했는가",
                        "수종별 적지 기준, 표고, 방위, 토양조건과 수종 적합성을 확인했는가",
                        "단순림·혼효림 여부와 혼효 조림 시 수종별 식재비율 및 배치방법을 명기했는가",
                        "묘령, 수고, 근원경, H/D율, 포트묘·나근묘 구분과 묘목 검사증을 확인했는가",
                        "ha당 식재 본수, 식재 간격, 식혈 규격, 식재 시기, 멀칭 계획을 검토했는가",
                        "묘목 운반비, 보호자재비, 비료·토양개량제, 설계비·감리비가 내역에 반영되었는가",
                        "설계자 산림기술자 자격, 소속, 자격증 번호와 감리자 선임 대상 여부를 확인했는가"));
            }
            if (executionStep) {
                groups.add(new Group("HTML 보강 - 조림 실행 누락점",
                        "사업지 경계 표시가 현존하고 설계도면과 일치하는가",
                        "실측 식재 면적과 설계 면적 오차가 10% 이내인가",
                        "ha당 실측 식재 본수가 설계 기준 이상이며 오차가 10% 이내인가",
                        "반입 묘목 수종, 수고, 근원경, 묘령이 설계 규격과 일치하는가",
                        "묘목 뿌리 건조·손상, 병해충 감염, 가식 상태를 현장에서 확인했는가",
                        "식재 간격, 등고선 방향 식재, 식혈 규격, J자 식재 방지, 식재 깊이, 답압을 확인했는가",
                        "지주목, 보호대, 멀칭재, 밑거름 등 묘목 보호조치가 설계 기준대로 시공되었는가",
                        "활착률 90% 이상 여부와 90% 미만 구역의 재식재 계획을 확인했는가",
                        "계곡부·수계 주변 완충지 최소 10m 유지와 작업로·통행로 원상복구를 확인했는가",
                        "묘목 검사증, 납품 확인서, 식재 전·중·후 사진, 실측도, 정산 증빙이 구비되었는가"));
                groups.add(new Group("HTML 보강 - 조림 실측 판정 기준",
                        "식재 본수 오차는 ±10% 이내 적합, ±10~20% 조건부, ±20% 초과 부적합으로 판정하는가",
                        "식재 면적 오차는 ±10% 이내 적합, ±10~15% 조건부, ±15% 초과 부적합으로 판정하는가",
                        "활착률은 90% 이상 적합, 80~90% 조건부, 80% 미만 부적합·재식재 필요로 판정하는가"));
            }
        }

        if ("솎아베기".equals(operation)) {
            if (designStep) {
                groups.add(new Group("HTML 보강 - 솎아베기 설계 누락점",
                        "조림 후 최초 솎아베기 시 15년 이상 경과 여부를 확인했는가",
                        "ha당 현존 본수가 솎아베기 실행 기준 본수 이상인가",
                        "수관울폐도와 임분 과밀 상태로 솎아베기 필요성이 인정되는가",
                        "전회 솎아베기 후 5년 이상 경과 여부와 중복·과다 시업 여부를 확인했는가",
                        "풀베기·어린나무가꾸기 대상지와 혼동되지 않도록 임령을 검토했는가",
                        "경사 35도 이상 급경사지에서 기계작업 투입 제한을 검토했는가",
                        "임령, 영급, DBH, 평균수고, ha당 현존재적, 표고, 토양·입지 조건을 기재했는가",
                        "간벌율 20~35% 범위, 간벌 본수 산출근거, ha당 잔존 목표본수를 검토했는가",
                        "하층·상층·도태간벌 등 간벌 방식과 우량목 선발 기준을 명기했는가",
                        "벌채 신고 또는 허가, DBH 20cm 초과, 기준벌기령 미만 임목 포함 여부를 검토했는가",
                        "설계자·감리자 산림기술자 자격과 선임 적정성을 확인했는가"));
            }
            if (executionStep) {
                groups.add(new Group("HTML 보강 - 솎아베기 실행 누락점",
                        "실측 시업 면적과 설계 면적 오차가 10% 이내인가",
                        "미시업 구역, 추가 시업 구역, 설계 외 작업구역이 없는가",
                        "ha당 실측 잔존본수가 설계 잔존본수 대비 ±10% 이내인가",
                        "수종별 잔존본수 분포와 전체 구역 잔존목 균등 분포가 적정한가",
                        "미래목 또는 우량목이 잔존하고 주변 경쟁목 제거가 적정한가",
                        "잔존목 수피 박리, 줄기 절단, 뿌리 손상, 집재 경로 쓸림이 없는가",
                        "벌채목 근주 높이가 지표면 최대 10cm 이하인가",
                        "집재로 무단 개설, 토사 유출, 침식, 집재로 복구 미흡이 없는가",
                        "산물 처리 방법이 설계서와 일치하고 잔재물 폭·높이·집적 위치가 기준에 맞는가",
                        "산물 수익 발생 시 계량서와 정산 반영 근거가 구비되었는가"));
                groups.add(new Group("HTML 보강 - 솎아베기 실측 판정 기준",
                        "잔존본수 오차는 ±10% 이내 적합, ±10~20% 조건부, ±20% 초과 부적합으로 판정하는가",
                        "시업 면적 오차는 ±10% 이내 적합, ±10~15% 조건부, ±15% 초과 부적합으로 판정하는가",
                        "산물 처리율은 80% 이상 적합, 60~80% 조건부, 60% 미만 부적합으로 판정하는가"));
            }
        }
    }

    private Group operationPlanGroup(String operation) {
        switch (operation) {
            case "조림사업":
                return new Group("조림사업 대상지 선정",
                        "조림 목적과 산림기능, 복구·경제림·공익림 등 사업목표가 명확한가",
                        "조림 적지, 경사, 토양, 표고, 방위, 배수 등 입지 조건을 검토했는가",
                        "수종 선택이 현장 입지와 재해 유형, 병해충 위험에 적합한가",
                        "산지전용·보전산지, 보호구역, 상수원·문화재 구역 등 제한요소를 확인했는가",
                        "식재 본수, 식재시기, 묘목 수급, 산물정리, 사후관리 계획을 검토했는가",
                        "산주·주민·관계기관 협의와 민원 가능성을 확인했는가");
            case "풀베기":
                return new Group("풀베기 대상지 선정",
                        "이전 풀베기 또는 조림지 관리 이력을 확인했는가",
                        "조림년도, 수종, 식재본수, 활착률, 고사율, 생장상태를 확인했는가",
                        "경쟁잡초, 관목, 칡 등의 피도와 높이가 조림목 생장을 방해하는가",
                        "조림목이 일조, 수분, 양분 경쟁을 심하게 받는가",
                        "산불·산사태 등 재해위험 저감 필요성이 있는가",
                        "작업 시기, 횟수, 반복관리 기간이 조림수종과 입지에 적절한가");
            case "덩굴제거":
                return new Group("덩굴제거 대상지 선정",
                        "덩굴류 발생 정도와 피도를 조사했는가",
                        "조림목·어린나무의 수관 피복, 줄기 감김, 굽음 등 생장저해를 확인했는가",
                        "덩굴류 수고, 굵기, 밀도 등 제거 난이도를 평가했는가",
                        "방치 시 생장지연, 고사, 형질저하 우려 수준을 판단했는가",
                        "수해지, 산불피해지 등 덩굴 확산 가속 가능성을 검토했는가",
                        "반복 덩굴제거 이력과 재발 여부를 확인했는가");
            case "어린나무가꾸기":
                return new Group("어린나무가꾸기 대상지 선정",
                        "조림연도와 조림수종의 생장단계를 확인했는가",
                        "임분 조밀도와 생장경쟁 상태를 진단했는가",
                        "고사목, 불량목, 경급 불균형 여부를 확인했는가",
                        "우량목의 생장 잠재력과 수형, 피해, 병해충 피해를 판단했는가",
                        "미실시 시 생장지연, 결생, 경급 축소 위험을 검토했는가",
                        "산불, 풍해, 적설, 병해충 등 재해취약성 개선 필요성을 확인했는가");
            case "가지치기":
                return new Group("가지치기 대상지 선정",
                        "가지치기 대상 미래목 또는 우량목이 명확히 선정되어 있는가",
                        "가지치기 목적이 목재품질 향상, 수형관리, 통행안전 등으로 명확한가",
                        "대상목의 수세, 수형, 병해충 피해, 물리적 피해를 확인했는가",
                        "산 가지치기 시 11월부터 이듬해 5월 전까지의 작업 가능성을 검토했는가",
                        "톱 사용이 가능한 작업조건과 안전한 작업높이를 검토했는가",
                        "과도한 가지 제거로 생육이 저하될 가능성을 검토했는가");
            case "솎아베기":
                return new Group("솎아베기 대상지 선정",
                        "조림연도, 수종, 경급 등 임분 기본 정보를 확인했는가",
                        "수종별 시업기준에 맞는 사업인지 검토했는가",
                        "사업 후 간벌후 입목본수기준 충족 가능성을 검토했는가",
                        "임분 조밀도, 생장경쟁, 수관폐쇄, 불량경급을 확인했는가",
                        "간벌 미실시 시 임분 밀폐, 생장지연, 입목 품질저하 위험을 검토했는가",
                        "자연갱신·하층식생 발달과 향후 육성의 연계성을 검토했는가");
            case "천연림보육":
                return new Group("천연림보육 대상지 선정",
                        "자연갱신에 의해 형성된 수목 위주의 임분인가",
                        "복층·이령 구조 형성 가능성이 있는가",
                        "과밀·과소 등 임분 구조상 보육 필요성이 있는가",
                        "생육불량목, 경합목, 고사목 등 관리 대상목이 있는가",
                        "보육 중심 관리가 인위적 조림보다 효율적인 대상지인가",
                        "보육작업이 생태계에 부정적 영향을 줄 가능성을 검토했는가");
            case "천연림개량":
                return new Group("천연림개량 대상지 선정",
                        "경제성이 낮은 잡목 위주로 수종 갱신이나 강도 높은 개량이 필요한가",
                        "개량 후 유용 활엽수나 침엽수가 일정 본수 이상 확보될 수 있는가",
                        "토양 비옥도와 지위가 개량 효과를 기대할 수준인가",
                        "기계화 작업과 산물 수집이 가능한가",
                        "경제림육성단지 포함 여부를 확인했는가",
                        "주변 임반과의 연속성과 관리 효율성을 확보할 수 있는가");
            case "산불예방 숲가꾸기":
                return new Group("산불예방 숲가꾸기 대상지 선정",
                        "산불 숲 관리 우선지역 A·B등급 대상 여부를 확인했는가",
                        "소나무류 침엽수 분포와 과밀도를 확인했는가",
                        "생활권, 산촌, 도로변, 산책로 등 산불취약시설 인접 여부를 확인했는가",
                        "풍향, 지형에 따른 산불확산 예상 경로를 검토했는가",
                        "방화선 또는 완충구역 필요지를 판정했는가",
                        "산불예방 미실시 시 확산·피해 확대 위험을 평가했는가");
            default:
                return new Group("공익림기능증진 대상지 선정",
                        "생활권, 도로, 등산로, 하천, 농경지와의 인접성을 확인했는가",
                        "산사태, 토사유출, 사면 경사, 토심, 암반, 배수상태를 확인했는가",
                        "계류, 수원지, 상수원과의 연계성과 수질보전 필요성을 검토했는가",
                        "경관 개선 필요성과 생태교란식물·덩굴류 확산 정도를 확인했는가",
                        "하층식생과 자연갱신 저해 정도를 확인했는가",
                        "미실시 시 사면불안정, 경관저하 등 공익기능 저하 위험을 검토했는가");
        }
    }

    private Group operationDesignGroup(String operation) {
        switch (operation) {
            case "조림사업":
                return new Group("조림사업 설계",
                        "설계설명서, 사업비산출서, 수량산출서, 위치도, 사업지도, 필지별 사업내역서가 포함되어 있는가",
                        "수종별 적지 기준, 묘목 규격, 묘목수급계획, 식재 본수와 간격이 명확한가",
                        "식혈 규격, 식재 방식, 멀칭·보호대·지주목·비료 등 보호조치를 설계에 반영했는가",
                        "산불·산사태 피해지의 경우 피해지 현황도, 피해조사서, 고사목 제거 범위를 반영했는가",
                        "묘목비, 운반비, 노무비, 보호자재비, 안전관리비, 설계·감리비가 내역에 반영되어 있는가",
                        "도면에 사업경계, 식재구역, 수계·보호구역, 묘목 반입경로가 명확히 표시되어 있는가");
            case "풀베기":
                return new Group("풀베기 설계",
                        "조림수종, 조림연도, 본수, 활착률에 따른 필요성을 검토했는가",
                        "잡초, 관목, 초본류의 피도와 높이 조사를 반영했는가",
                        "전면베기, 줄베기, 부분베기 등 작업방식이 적정한가",
                        "기계작업과 인력작업 병행 여부를 구분했는가",
                        "토사유출, 경사도 등 재해취약지 작업강도를 조정했는가",
                        "재발생 구간의 반복관리 주기와 잔재물 처리계획을 반영했는가");
            case "덩굴제거":
                return new Group("덩굴제거 설계",
                        "칡, 다래, 가시박 등 덩굴류 발생 밀도를 반영했는가",
                        "조림목 수관·줄기 감김 여부를 설계에 반영했는가",
                        "덩굴 절단, 뿌리제거, 약제처리 등 공법 적용 타당성을 검토했는가",
                        "고사위험목 또는 덩굴 피해목을 구분했는가",
                        "경사, 암반 등 접근장애구간을 설계에 반영했는가",
                        "덩굴 재확산 방지와 반복관리 필요구역을 명시했는가");
            case "어린나무가꾸기":
                return new Group("어린나무가꾸기 설계",
                        "임령, 경급, 수고, 생장상태 조사 결과를 반영했는가",
                        "우량목과 불량목 선별 기준이 명확한가",
                        "가지치기, 덩굴제거, 밀도조절 등 복합공정 필요성을 검토했는가",
                        "제거율, 잔존본수, 적정 간격 기준을 준수했는가",
                        "수형개선 목적의 작업고와 절단높이를 설정했는가",
                        "벌도구역과 작업구역의 안전성을 검토했는가");
            case "가지치기":
                return new Group("가지치기 설계",
                        "가지치기 대상목과 제외목 기준을 명확히 했는가",
                        "미래목 또는 우량목 중심으로 대상목을 선정했는가",
                        "가지치기 높이, 절단각도, 작업시기를 설계에 반영했는가",
                        "톱 사용, 고소작업, 경사지 작업 안전대책을 반영했는가",
                        "목리손상과 과도한 가지 제거 방지 기준을 시방서에 명시했는가",
                        "가지치기 산물 처리방법을 설계에 반영했는가");
            case "솎아베기":
                return new Group("솎아베기 설계",
                        "임분밀도, 경급분포, 수형, 생장경쟁 분석 결과를 반영했는가",
                        "제거 대상목 선정기준이 명확한가",
                        "간벌 강도 설정 기준을 준수했는가",
                        "잔존목의 균형과 수관확대 가능성을 고려했는가",
                        "집재·운반 경로와 장비 진입 가능성을 검토했는가",
                        "산불·산사태 위험 증가 방지를 위한 간벌 범위 조정을 검토했는가");
            case "천연림보육":
                return new Group("천연림보육 설계",
                        "ha당 미래목 본수 설정이 적합한가",
                        "미래목 선정 기준과 배치가 적합한가",
                        "미래목 생장을 저해하는 경합목 범위를 설정했는가",
                        "중층 및 하층의 유용활엽수와 치수 보호 계획이 있는가",
                        "수관울폐도와 밀도 조절 계획이 적정한가",
                        "혼효림 관리와 가지치기 대상 미래목 구분이 되어 있는가");
            case "천연림개량":
                return new Group("천연림개량 설계",
                        "개량 대상지 선정 사유가 타당한가",
                        "제거 대상 불량목 기준이 명확한가",
                        "개량 후 잔존시킬 유용 수종을 정확히 파악했는가",
                        "후계림 조성을 위한 천연갱신 유도 계획이 있는가",
                        "개량 또는 벌채 강도가 지침을 준수하는가",
                        "잔존목 보호와 산물처리 계획이 포함되어 있는가");
            case "산불예방 숲가꾸기":
                return new Group("산불예방 숲가꾸기 설계",
                        "산불 숲 관리 우선지역 A·B등급을 고려해 대상지를 선정했는가",
                        "지표연료, 하층식생, 관목층 구조를 반영했는가",
                        "수관하단 높이 확보와 수관격리 계획을 설정했는가",
                        "연료연속성 차단과 가연물 제거 구간을 설계했는가",
                        "용천수, 습지 등 산불확산 완충구역을 고려했는가",
                        "잔재물 처리와 산불유입경로 차단 계획을 반영했는가");
            default:
                return new Group("공익림기능증진 설계",
                        "보호림, 수원함양림, 경관림 기능에 부합하는 작업강도를 설정했는가",
                        "생활권, 하천, 경사도 등 공익기능 요소를 반영했는가",
                        "산불, 산사태 등 재해위험 저감 중심 설계를 반영했는가",
                        "경관, 휴양, 수질보전 등 공익기능 향상 목표를 반영했는가",
                        "최소개입 원칙을 준수했는가",
                        "하층식생과 자생식생 훼손 최소화 계획을 세웠는가");
        }
    }

    private Group operationExecutionGroup(String operation) {
        switch (operation) {
            case "조림사업":
                return new Group("조림사업 시행",
                        "사업지 경계와 식재구역이 설계도면과 일치하는가",
                        "묘목 수종, 규격, 수량, 품질확인서가 설계와 일치하는가",
                        "식재 간격, 식혈 규격, 식재 깊이, 뿌리 펴짐, 답압이 적정한가",
                        "등고선 방향 식재와 경사지 토사유출 방지 조치를 이행했는가",
                        "지주목, 보호대, 멀칭, 밑거름 등 보호조치를 설계대로 시공했는가",
                        "식재 중 묘목 건조 방지, 가식 상태, 기상 불량 시 작업중지 기준을 지켰는가");
            case "풀베기":
                return new Group("풀베기 시행",
                        "조림목 초두부 절단을 방지하고 중심목을 보호했는가",
                        "설계된 전면·줄·부분베기 방식을 준수했는가",
                        "예초기 작업 시 작업자 간 안전거리와 비산물 안전조치를 확보했는가",
                        "경사지에서 절단 품질과 작업 균일성을 유지했는가",
                        "미작업 구간 또는 과도한 집중 작업이 없는가",
                        "풀베기 잔재가 조림목 생장을 방해하지 않는가");
            case "덩굴제거":
                return new Group("덩굴제거 시행",
                        "줄기 절단 후 상부 걸림을 제거했는가",
                        "수관과 줄기 손상을 방지했는가",
                        "뿌리 또는 지하경 재발방지 조치를 시행했는가",
                        "약제 사용 구간은 안전기준과 적용범위를 준수했는가",
                        "과도한 하층식생 제거를 피했는가",
                        "누락 덩굴과 재발 가능 구간을 보완했는가");
            case "어린나무가꾸기":
                return new Group("어린나무가꾸기 시행",
                        "제거목 기준을 준수했는가",
                        "잔존본수와 적정 간격을 유지했는가",
                        "잔존목 줄기와 가지 손상을 방지했는가",
                        "수형개선과 생장공간 확보가 목적에 맞게 이루어졌는가",
                        "가지치기 또는 덩굴제거 세부 공정을 필요한 구간에 적용했는가",
                        "산물 정리가 작업구역 통행과 생장에 지장을 주지 않는가");
            case "가지치기":
                return new Group("가지치기 시행",
                        "가지치기는 대상 미래목 또는 우량목에 한해 실시했는가",
                        "톱을 사용해 절단면을 균일하게 처리했는가",
                        "절단각도와 절단높이가 기준에 맞는가",
                        "목리손상, 껍질 찢김, 균열을 방지했는가",
                        "과도한 가지 제거로 생육을 저해하지 않았는가",
                        "고소작업과 경사지 작업 안전조치를 확보했는가");
            case "솎아베기":
                return new Group("솎아베기 시행",
                        "간벌률과 제거본수 기준을 준수했는가",
                        "제거 대상목과 잔존목 구분이 명확한가",
                        "벌도 방향을 설정하여 잔존목 손상을 최소화했는가",
                        "체인톱 작업 안전거리와 절단 품질을 확보했는가",
                        "집재·운반 시 잔존목과 토양 훼손을 최소화했는가",
                        "집재로 주변 정리와 흔적 최소화를 확인했는가");
            case "천연림보육":
                return new Group("천연림보육 시행",
                        "미래목 선목 누락이 없는가",
                        "미래목 생장을 방해하는 경합목을 적정하게 제거했는가",
                        "보호목과 하층 유용수종을 제거하지 않았는가",
                        "혼효림 구조와 치수 보호가 유지되는가",
                        "가지치기 대상 미래목을 구분해 작업했는가",
                        "작업이 생태계에 과도한 교란을 주지 않았는가");
            case "천연림개량":
                return new Group("천연림개량 시행",
                        "불량목 제거 기준을 준수했는가",
                        "잔존 유용수종과 후계림 조성 기반을 보호했는가",
                        "개량 강도가 과도하지 않은가",
                        "천연갱신을 유도할 공간과 광환경을 확보했는가",
                        "장비 작업으로 토양과 잔존목이 훼손되지 않았는가",
                        "산물 정리가 계류부와 경사면에 피해를 주지 않는가");
            case "산불예방 숲가꾸기":
                return new Group("산불예방 숲가꾸기 시행",
                        "하층식생과 관목 정리가 설계 목적에 맞게 이루어졌는가",
                        "수관하단 높이와 수관격리 품질을 확보했는가",
                        "연료축적을 줄이고 연료연속성 차단 구간을 확보했는가",
                        "산불위험 잔재물을 방치하지 않았는가",
                        "작업 중 화기, 연료, 스파크 관리 기준을 준수했는가",
                        "산불취약구역을 우선 작업했는가");
            default:
                return new Group("공익림기능증진 시행",
                        "하층식생을 과도하게 제거하지 않았는가",
                        "경관, 휴양, 수질보전 목적에 맞게 작업했는가",
                        "생활권 민원과 통행 안전을 관리했는가",
                        "재해위험 저감과 생태계 훼손 최소화를 동시에 고려했는가",
                        "보호림, 수원함양림, 경관림 기능이 훼손되지 않았는가",
                        "산물 정리가 경관과 산불위험에 부정적 영향을 주지 않는가");
        }
    }

    private Group operationQualityGroup(String operation) {
        switch (operation) {
            case "조림사업":
                return new Group("조림사업 품질 기준",
                        "실측 식재 면적과 식재 본수가 설계 기준과 허용오차 내에 있는가",
                        "식재 간격, 식재 깊이, 뿌리 상태, 답압, 묘목 직립 상태가 적정한가",
                        "묘목 활착 상태, 고사목, 병해충 감염, 뿌리 건조·손상 여부를 확인했는가",
                        "보호대, 지주목, 멀칭, 비료 등 보호조치 누락이 없는가",
                        "계곡부·수계 완충지, 배수로, 작업로 원상복구 등 환경·안전 조치가 적정한가",
                        "준공 후 활착률 미달 구역의 재식재 계획과 보완지시가 정리되었는가");
            case "풀베기":
                return new Group("풀베기 품질 기준",
                        "절단높이 5~10cm 표준을 준수했는가",
                        "중심목과 어린나무 주변을 과도하게 절단하지 않았는가",
                        "비산물 안전조치를 준수했는가",
                        "미작업 구간이나 작업 편차가 없는가",
                        "경사구간에서도 예초기 작업 품질을 유지했는가",
                        "피해목, 고사목, 생존목 조사가 필요한 구간을 확인했는가");
            case "덩굴제거":
                return new Group("덩굴제거 품질 기준",
                        "줄기 절단 후 상부 걸림을 제거했는가",
                        "주요 수목 수관과 줄기 손상이 없는가",
                        "뿌리와 지하경 제거 등 재발방지 조치가 되었는가",
                        "과도한 하층식생 제거가 없는가",
                        "덩굴 재발 가능 구간과 미정리 구간이 없는가",
                        "양호·불량 구분과 보완작업 지시가 가능한가");
            case "어린나무가꾸기":
                return new Group("어린나무가꾸기 품질 기준",
                        "잔존본수 기준을 충족했는가",
                        "제거목 기준이 경합목, 비생장목, 고사목 기준과 맞는가",
                        "수형개선 상태와 수간직립성이 적정한가",
                        "잔존목 줄기와 가지 손상이 없는가",
                        "임분의 균형적 구조가 유지되는가",
                        "가지치기 높이와 제거대상목 존치 여부를 확인했는가");
            case "가지치기":
                return new Group("가지치기 품질 기준",
                        "절단높이와 절단각도가 표준에 맞는가",
                        "목리손상, 껍질 찢김, 균열이 없는가",
                        "가지 절단 후 절단면이 균일한가",
                        "고소작업 구간의 안전과 품질이 확보되었는가",
                        "과도한 가지 제거로 생육저해가 발생하지 않는가",
                        "가지치기 대상 외 나무를 작업하지 않았는가");
            case "솎아베기":
                return new Group("솎아베기 품질 기준",
                        "간벌률 기준을 준수했는가",
                        "제거본수, 경급, 재적 등 산출근거가 타당한가",
                        "벌도 방향이 잔존목 보호에 적정한가",
                        "체인톱 절단면, 절단높이, 안전거리를 확인했는가",
                        "집재·운반 시 잔존목과 토양 훼손이 최소화되었는가",
                        "집재로 주변 정리와 흔적 최소화가 되었는가");
            case "천연림보육":
                return new Group("천연림보육 품질 기준",
                        "미래목 선정과 분포가 적정한가",
                        "미래목 생장 경합목 제거가 적정한가",
                        "보호목과 하층 유용수종이 보존되었는가",
                        "혼효림 구조와 생물다양성이 유지되는가",
                        "가지치기 대상과 높이가 적정한가",
                        "작업 후 생태계 교란과 산물 방치가 없는가");
            case "천연림개량":
                return new Group("천연림개량 품질 기준",
                        "개량 목적과 잔존 수종 구성이 일치하는가",
                        "불량목 제거와 유용수종 보존이 기준에 맞는가",
                        "후계림 조성을 위한 광환경이 확보되었는가",
                        "벌채강도가 과도하지 않은가",
                        "토양 훼손과 잔존목 손상을 최소화했는가",
                        "개량 후 관리 필요 구간을 표시했는가");
            case "산불예방 숲가꾸기":
                return new Group("산불예방 숲가꾸기 품질 기준",
                        "하층식생 제거와 관목 정리가 적정한가",
                        "수관하단 높이가 확보되었는가",
                        "연료축적 감소 상태가 확인되는가",
                        "산불취약구역을 우선 작업했는가",
                        "연료연속성 차단 구간 품질이 확보되었는가",
                        "위험구역 산물이 수집·반출 또는 적정 처리되었는가");
            default:
                return new Group("공익림기능증진 품질 기준",
                        "경관, 휴양, 수질보전 목적 달성 정도가 확인되는가",
                        "하층식생과 자생식생 훼손을 최소화했는가",
                        "생활권 주변 미관과 통행 안전을 확보했는가",
                        "재해위험 저감 효과가 확인되는가",
                        "등고선 방향 정리 등 산물처리가 적정한가",
                        "주민 민원과 생태 영향 보완사항을 기록했는가");
        }
    }

    private Group operationMaterialGroup(String operation) {
        switch (operation) {
            case "조림사업":
                return new Group("조림사업 산물·현장정리",
                        "식재 전 고사목, 피해목, 장애물, 잔재물 정리 범위가 설계와 일치하는가",
                        "산불·재해 피해지 산물 정리와 반출·파쇄 계획이 현장에 맞게 이행되었는가",
                        "식재 작업 중 발생한 포장재, 비닐, 보호자재 잔재가 방치되지 않았는가",
                        "작업로, 묘목 반입경로, 통행로가 원상 복구되었는가");
            case "풀베기":
                return new Group("풀베기 산물처리",
                        "풀, 덩굴, 잎, 잡초류는 임지 내 잔존 원칙을 적용했는가",
                        "조림목 피해 방지를 위해 필요한 부분만 제거했는가",
                        "조림목 손해 발생 시 수거·반출 필요성을 검토했는가",
                        "산물 방치가 산불위험이나 생장장애를 높이지 않는가");
            case "덩굴제거":
                return new Group("덩굴제거 산물처리",
                        "덩굴, 줄기, 폐목을 식생 피해가 없도록 집적했는가",
                        "현장 매립을 금지하고 모아 정리했는가",
                        "부산물 활용 가능 시 별도 집적 후 재활용 계획을 검토했는가",
                        "덩굴 재발을 유발하는 잔존부가 없는가");
            case "어린나무가꾸기":
                return new Group("어린나무가꾸기 산물처리",
                        "불량목과 가지를 등고선 방향과 경사도를 고려해 정리했는가",
                        "집적 금지 또는 제한 기준을 준수했는가",
                        "부산물 발생량이 과다할 경우 부분 반출을 검토했는가",
                        "잔존목 생장과 현장 통행에 지장이 없도록 정리했는가");
            case "가지치기":
                return new Group("가지치기 산물처리",
                        "절단 가지가 잔존목 생장과 통행을 방해하지 않도록 정리되었는가",
                        "등고선 방향 정리 또는 지정 집적 기준을 검토했는가",
                        "생활권, 등산로, 도로 주변 가지 방치가 없는가",
                        "병해충 또는 산불위험 산물의 별도 처리를 검토했는가");
            case "솎아베기":
                return new Group("솎아베기 산물처리",
                        "벌채목과 가지 방치가 없는가",
                        "집재, 파쇄, 반출 기준을 준수했는가",
                        "집재·운반 과정에서 잔존목과 토양 훼손을 방지했는가",
                        "하천, 습지, 도로 유입 위험 구간을 정리했는가");
            case "산불예방 숲가꾸기":
                return new Group("산불예방 산물처리",
                        "산불방지대와 작업로 주변 산물을 집중 정리했는가",
                        "위험구역 산물을 전량 수집했는가",
                        "산불취약지 산물은 임외반출 또는 바이오매스 활용을 검토했는가",
                        "연료축적을 증가시키는 잔재물 방치가 없는가");
            case "공익림기능증진":
                return new Group("공익림 산물처리",
                        "가지와 벌채목을 등고선 방향으로 정리했는가",
                        "주요 통로, 생활권, 경관·환경 영향을 고려했는가",
                        "산불위험구역은 필요시 반출·수집했는가",
                        "경관 영향이 최소화되도록 정리했는가");
            default:
                return new Group("천연림 산물처리",
                        "산물을 단목처리하거나 등고선 방향으로 정리했는가",
                        "계곡부와 하천 주변 산물 방치가 없는가",
                        "후계림 조성이나 자연갱신을 방해하지 않는가",
                        "활용 가능한 산물의 반출·자원화 가능성을 검토했는가");
        }
    }

    private Group operationDesignChangeGroup(String operation) {
        if ("풀베기".equals(operation)) {
            return new Group("풀베기 설계변경 검토",
                    "작업 난이도와 경사로 작업량 변경이 필요한가",
                    "암반, 절벽 등 불가작업 구간이 추가 발견되었는가",
                    "잡초·관목 피도와 높이가 설계와 다른가",
                    "작업시기 또는 반복관리 기준 변경이 필요한가");
        }
        if ("덩굴제거".equals(operation)) {
            return new Group("덩굴제거 설계변경 검토",
                    "덩굴 밀도와 피복률이 설계보다 상이한가",
                    "뿌리제거, 약제처리, 지상부 제거 방식 변경이 필요한가",
                    "재발 가능 구간 또는 누락 구간이 새로 확인되었는가",
                    "접근장애구간으로 인력·장비 변경이 필요한가");
        }
        if ("어린나무가꾸기".equals(operation)) {
            return new Group("어린나무가꾸기 설계변경 검토",
                    "잔존본수 기준 충족이 어려운 구간이 있는가",
                    "제거목 기준 조정이 필요한가",
                    "가지치기 또는 덩굴제거 추가 공정이 필요한가",
                    "수형개선과 산물처리 방식 변경이 필요한가");
        }
        if ("가지치기".equals(operation)) {
            return new Group("가지치기 설계변경 검토",
                    "대상목 수량 또는 작업높이가 설계와 다른가",
                    "고소작업 위험으로 공법 변경이 필요한가",
                    "작업시기와 작업인력 변경이 필요한가",
                    "목리손상 방지를 위한 추가 기준이 필요한가");
        }
        if ("솎아베기".equals(operation)) {
            return new Group("솎아베기 설계변경 검토",
                    "간벌률 변경이 필요한가",
                    "밀도 과다 또는 수형 개선 필요로 제거 대상목 기준 조정이 필요한가",
                    "집재·운반 공법 변경이 필요한가",
                    "장비 진입 불가 또는 안전위험구역이 추가되었는가");
        }
        return new Group("작업종 설계변경 검토",
                "작업목적과 현장 조건이 설계와 달라졌는가",
                "공종 범위, 작업강도, 산물처리 방식 변경이 필요한가",
                "보호종, 습지, 생활권 민원 등 신규 제한요인이 발견되었는가",
                "변경 후 품질, 안전, 환경, 예산 영향이 재검토되었는가");
    }

    private void addStandardPlotIfRelevant(List<Group> groups, String operation) {
        Group group = standardPlotGroup(operation);
        if (group != null) {
            groups.add(group);
        }
    }

    private Group standardPlotGroup(String operation) {
        switch (operation) {
            case "풀베기":
                return new Group("표준지 조사 - 풀베기",
                        "설계표준지 조사비율은 사업면적의 1% 이상인가",
                        "감리표준지 조사비율은 사업면적의 2% 이상인가",
                        "표준지 크기는 200m2 원칙이며, 소면적 예외 시 100m2 적용 근거가 있는가",
                        "설계표준지는 황색 테이프, 감리표준지는 적색 테이프로 표시했는가",
                        "조림수종, 조림목 본수, 고사목 본수, 피해목 본수, 제거식생을 조사했는가",
                        "활착률 50% 미만 또는 80% 미만 조림지의 후속 판단을 기록했는가");
            case "덩굴제거":
                return new Group("표준지 조사 - 덩굴제거",
                        "설계표준지 조사비율은 본수·피복도 모두 사업면적의 0.5%인가",
                        "본수조사는 50m2, 피복도조사는 100m2 기준을 적용했는가",
                        "감리표준지 조사비율은 사업면적의 1% 이상인가",
                        "설계표준지는 황색, 감리표준지는 적색 마킹테이프로 표시했는가",
                        "GPS 좌표, 주두부 직경 1cm 이상 칡덩굴 본수, 피복도 5단계, 경사도와 장애물을 기록했는가",
                        "감리 시 양호·불량 처리 뿌리, 누락 뿌리, 지상부 제거 효과를 조사했는가");
            case "어린나무가꾸기":
                return new Group("표준지 조사 - 어린나무가꾸기",
                        "설계표준지 조사비율은 사업면적의 0.5%인가",
                        "감리표준지 조사비율은 유령림 단계에서 0.25% 이상인가",
                        "표준지 크기는 100m2 기준을 적용했는가",
                        "설계표준지는 황색, 감리표준지는 적색 마킹테이프로 표시했는가",
                        "조림목 본수, 흉고직경, 수고, 가지치기 본수, 제거대상목 종류와 피복도를 조사했는가",
                        "치수림 단계에서 표준지 생략 시 전 지역 예비검사와 보완작업 지시를 기록했는가");
            case "솎아베기":
                return new Group("표준지 조사 - 솎아베기",
                        "설계표준지 조사비율은 사업면적의 1% 이상인가",
                        "감리표준지 조사비율은 사업면적의 0.5% 이상인가",
                        "표준지 크기는 100~400m2 범위이며 400m2 기본 원칙을 검토했는가",
                        "DBH 6cm 이상 교목을 2cm 괄약으로 측정했는가",
                        "수고, 입목축적, 간벌률, 제거대상목, 미래목 또는 형질우세목 표시를 기록했는가",
                        "표준지 배치, GPS 좌표, 경계표시, 보존 여부를 확인했는가");
            default:
                return null;
        }
    }

    private void addSelectionIfRelevant(List<Group> groups, String operation) {
        if ("솎아베기".equals(operation) || "천연림보육".equals(operation) || "천연림개량".equals(operation)) {
            groups.add(new Group("선목",
                    "미래목은 피압받지 않은 상층 우세목이며 폭목은 제외했는가",
                    "미래목은 줄기가 곧고 갈라지지 않으며 병해충·물리적 피해가 없는가",
                    "미래목 간 거리는 최소 5m 이상이고 임지 내 고르게 분포하는가",
                    "활엽수 ha당 200본 내외, 침엽수 ha당 200~400본 기준을 검토했는가",
                    "미래목은 가슴높이 10cm 폭 황색 수성페인트로 표시했는가",
                    "제거대상목은 미래목 생장을 억압하거나 수관·줄기에 피해를 주는 나무로 한정했는가",
                    "미래목과 중용목의 하층 보호목을 제거하지 않았는가",
                    "제거대상목은 가슴높이지름 10cm 이상 중심으로 적색 페인트 표식했는가"));
        }
    }

    private void addPruningDetailIfRelevant(List<Group> groups, String operation) {
        if ("어린나무가꾸기".equals(operation) || "솎아베기".equals(operation) || "천연림보육".equals(operation)) {
            groups.add(new Group("가지치기 세부 공정",
                    "가지치기 대상 미래목 또는 우량목이 명확히 구분되어 있는가",
                    "가지치기는 미래목 중심으로 실시하고 불필요한 대상목을 제외했는가",
                    "톱을 사용해 절단면을 균일하게 처리했는가",
                    "절단높이, 절단각도, 목리손상 방지 기준을 준수했는가",
                    "과도한 가지 제거로 생육저해가 발생하지 않는가",
                    "고소작업 또는 경사지 작업의 안전조치가 확보되었는가",
                    "가지치기 산물이 통행, 산불위험, 생장에 지장을 주지 않도록 정리되었는가"));
        }
    }

    @Override
    public void onBackPressed() {
        if (screen == 4) {
            showStepScreen();
        } else if (screen == 3) {
            showOperationScreen();
        } else if (screen == 2) {
            showRoleScreen();
        } else if (screen == 5) {
            showRoleScreen();
        } else {
            super.onBackPressed();
        }
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
    }

    private LinearLayout.LayoutParams buttonParams() {
        LinearLayout.LayoutParams params = matchWrap();
        params.setMargins(0, dp(5), 0, dp(5));
        return params;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private int getSystemBarHeight(String resourceName) {
        int id = getResources().getIdentifier(resourceName, "dimen", "android");
        if (id > 0) {
            return getResources().getDimensionPixelSize(id);
        }
        return 0;
    }

    private static class SavedInspectionFile {
        final File file;
        final String displayName;
        final String summary;
        final long createdMillis;

        SavedInspectionFile(File file, String displayName, String summary, long createdMillis) {
            this.file = file;
            this.displayName = displayName;
            this.summary = summary;
            this.createdMillis = createdMillis;
        }
    }

    private static class ChecklistItemRef {
        final String groupTitle;
        final int index;
        final String itemText;
        final String itemKey;

        ChecklistItemRef(String groupTitle, int index, String itemText, String itemKey) {
            this.groupTitle = groupTitle;
            this.index = index;
            this.itemText = itemText;
            this.itemKey = itemKey;
        }
    }

    private static class InspectionRecord {
        final File file;
        final Map<String, String> values = new HashMap<>();
        String role = "";
        String operation = "";
        String step = "";
        String savedAt = "";

        InspectionRecord(File file) {
            this.file = file;
        }
    }

    private static class PdfPageWriter {
        private static final int PAGE_WIDTH = 595;
        private static final int PAGE_HEIGHT = 842;
        private static final int MARGIN = 42;

        private final PdfDocument document = new PdfDocument();
        private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sectionPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint metaPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint footerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private PdfDocument.Page page;
        private Canvas canvas;
        private int pageNumber = 0;
        private int y = MARGIN;

        PdfPageWriter() {
            titlePaint.setColor(Color.rgb(31, 71, 44));
            titlePaint.setTextSize(18);
            titlePaint.setTypeface(Typeface.DEFAULT_BOLD);

            sectionPaint.setColor(Color.rgb(31, 71, 44));
            sectionPaint.setTextSize(14);
            sectionPaint.setTypeface(Typeface.DEFAULT_BOLD);

            bodyPaint.setColor(Color.rgb(32, 39, 32));
            bodyPaint.setTextSize(11);

            metaPaint.setColor(Color.rgb(60, 66, 58));
            metaPaint.setTextSize(10);

            footerPaint.setColor(Color.rgb(100, 108, 96));
            footerPaint.setTextSize(9);
            footerPaint.setTextAlign(Paint.Align.CENTER);

            startNewPage();
        }

        void addPageBreak() {
            finishCurrentPage();
            startNewPage();
        }

        void addTitle(String text) {
            addWrappedText(text, titlePaint, 0, 25);
            addSpacerSmall();
        }

        void addSection(String text) {
            addSpacerSmall();
            addWrappedText(text, sectionPaint, 0, 20);
        }

        void addKeyValue(String key, String value) {
            addWrappedText(key + ": " + value, metaPaint, 0, 15);
        }

        void addBody(String text, int indent) {
            addWrappedText(text, bodyPaint, indent, 16);
        }

        void addSpacer() {
            ensureSpace(10);
            y += 10;
        }

        void addSpacerSmall() {
            ensureSpace(5);
            y += 5;
        }

        void finish(OutputStream output) throws Exception {
            try {
                finishCurrentPage();
                document.writeTo(output);
            } finally {
                document.close();
            }
        }

        private void startNewPage() {
            pageNumber++;
            PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create();
            page = document.startPage(info);
            canvas = page.getCanvas();
            y = MARGIN;
        }

        private void finishCurrentPage() {
            if (page == null) {
                return;
            }
            canvas.drawText("- " + pageNumber + " -", PAGE_WIDTH / 2, PAGE_HEIGHT - 20, footerPaint);
            document.finishPage(page);
            page = null;
            canvas = null;
        }

        private void ensureSpace(int height) {
            if (y + height > PAGE_HEIGHT - MARGIN) {
                finishCurrentPage();
                startNewPage();
            }
        }

        private void addWrappedText(String text, Paint paint, int indent, int lineHeight) {
            String remaining = text == null ? "" : text.trim();
            if (remaining.length() == 0) {
                remaining = "-";
            }
            int maxWidth = PAGE_WIDTH - (MARGIN * 2) - indent;
            while (remaining.length() > 0) {
                int count = paint.breakText(remaining, true, maxWidth, null);
                if (count <= 0) {
                    count = 1;
                }
                if (count < remaining.length()) {
                    String candidate = remaining.substring(0, count);
                    int breakAt = Math.max(candidate.lastIndexOf(' '), Math.max(candidate.lastIndexOf('/'), candidate.lastIndexOf(',')));
                    if (breakAt > 6) {
                        count = breakAt + 1;
                    }
                }
                String part = remaining.substring(0, count).trim();
                if (part.length() == 0) {
                    part = remaining.substring(0, count);
                }
                ensureSpace(lineHeight);
                canvas.drawText(part, MARGIN + indent, y, paint);
                y += lineHeight;
                remaining = remaining.substring(count).trim();
            }
        }
    }

    private static class Group {
        final String title;
        final String[] items;

        Group(String title, String... items) {
            this.title = title;
            this.items = items;
        }
    }

    private abstract static class SimpleWatcher implements TextWatcher {
        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
        }
    }
}
