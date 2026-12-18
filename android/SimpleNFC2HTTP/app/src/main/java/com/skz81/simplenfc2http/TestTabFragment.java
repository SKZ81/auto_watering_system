package com.skz81.simplenfc2http;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.skz81.simplenfc2http.cultureProgram.*;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.DataFormatException;

public class TestTabFragment  extends Fragment {
    /* ProgamItem is used as a Custom Spinner Element */
    private static class ProgramItem {
        private final String uuid;
        private final String name;

        public ProgramItem(String uuid, String name) {
            this.uuid = uuid;
            this.name = name;
        }

        public String getUUID() {
            return uuid;
        }

        public String getName() {
            return name;
        }

        @NonNull
        @Override
        public String toString() {
            return name;
        }
    }

    private static final int FERTILIZER_COUNT = 3;
    private static final long SAVE_DELAY_MS = 5000;

    private MainActivity mainActivity;

    private final static String TAG = "AutoWatS-debugTagInjector";
    private Map<String, String> programs = new LinkedHashMap<String, String>();
    private String currentProgramUUID = null;

    private SeekBar daysPerRow;
    private Spinner programSpinner;
    private Button newProgramBtn;
    private Button deleteProgramBtn;
    private CultureProgramTimeline timeline;
    private CultureProgramEditor editor;
    private AppConfiguration config;

    private final Handler saveProgramHandler = new Handler(Looper.getMainLooper());
    private final Runnable saveProgramRunnable = () -> flushEditor();


    public TestTabFragment() {}
    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        mainActivity = (MainActivity) context;
    }

    public void flushEditor() {
        if (editor != null && editor.hasUnsavedChanges()) {
            updateProgramOnServer(editor.getProgram());
            editor.clearUnsavedChanges();
        }
    }

    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_test, container, false);
        config = AppConfiguration.instance();

        daysPerRow = view.findViewById(R.id.days_per_row);
        programSpinner = view.findViewById(R.id.programList);
        newProgramBtn = view.findViewById(R.id.newProgramBtn);
        deleteProgramBtn = view.findViewById(R.id.deleteProgramBtn);
        timeline = view.findViewById(R.id.culture_timeline);
        // TODO : configurable in XML
        timeline.setDaysPerRow(28);

        editor = view.findViewById(R.id.culture_program_editor);
        setupProgramSpinnerListener();

        // editor.setFertilizerCount(FERTILIZER_COUNT);

        editor.setOnProgramChangedListener(program -> {
            timeline.setProgram(program);
            daysPerRow.setMax(program.getDurationDays());

            saveProgramHandler.removeCallbacks(saveProgramRunnable);
            saveProgramHandler.postDelayed(saveProgramRunnable, SAVE_DELAY_MS);
        });

        daysPerRow.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(android.widget.SeekBar seekBar,
                                int value, boolean fromUser) {
                if (fromUser) timeline.setDaysPerRow(value);
            }
            @Override
            public void onStartTrackingTouch(android.widget.SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(android.widget.SeekBar seekBar) {}
        });

        newProgramBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                View programName = getLayoutInflater().inflate(R.layout.newprogram_popup, null);
                final EditText programNameEdit = programName.findViewById(R.id.programNameEdit);

                AlertDialogHelper.createAlertBuilder(getContext(),
                    "New Program", "Please enter new program's name:", true, programName,
                    new AlertDialogHelper.OnOkListener() {
                        public void call(DialogInterface dialog, int id) {
                            createProgramOnServer(programNameEdit.getText().toString());
                        }
                }).create().show();
            }
        });

        deleteProgramBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (currentProgramUUID == null || currentProgramUUID.isEmpty())
                    return;

                AlertDialogHelper.createAlertBuilder(getContext(),
                    "Delete Program", "Do you really want to delete program '" + programs.get(currentProgramUUID) + "' ?", true, null,
                    new AlertDialogHelper.OnOkListener() {
                        public void call(DialogInterface dialog, int id) {
                            deleteProgramOnServer(currentProgramUUID);
                        }
                    }).create().show();
            }
        });

        requestUUIDListUpdate();

        return view;
    }

    @Override
    public void onPause() {
        super.onPause();
        flushEditor();
    }

    private void displayProgram(CultureProgram program) {
        mainActivity.runOnUiThread(() -> {
            timeline.setProgram(program);
            editor.setProgram(program);
            daysPerRow.setMax(program.getDurationDays());
            daysPerRow.setProgress(
                Math.min(daysPerRow.getProgress(), daysPerRow.getMax())
            );
            // Plante au jour 37
            // timeline.setCurrentDay(37);
        });
    }

    private void createProgramOnServer(String name) {
        try {
            String programJson = new CultureProgram("", name, -1).toJson().toString();
            Log.d(TAG, "create program, json=" + programJson);

            new AuthenticationManager(new SendToServerTask.ReplyListener() {

                @Override
                public void onRequestFailure(int errorCode, String data) {
                    onError("Error creating culture program: HTTP "
                        + errorCode + ((data != null) ? ", " + data : ""));
                }

                @Override
                public void onReplyFromServer(String data) {
                    try {
                        JSONObject json = new JSONObject(data);
                        String uuid = json.getString("uuid");
                        mainActivity.toastDisplay(TAG, "Program created, uuid=" + uuid, true);
                        programs.put(uuid, name);
                        updateProgramSpinnerValues(uuid);
                    } catch (JSONException e) {
                        onError("Error deserializing server JSON response (" + data + "): " +
                                e.getMessage());
                    }
                }

                @Override
                public void onError(String error) {
                    mainActivity.toastDisplay(TAG, error, true);
                }

            }).POST(config.getServerURL() + config.PROGRAM_CREATE, programJson);
        } catch (JSONException e) {
            mainActivity.toastDisplay(
                TAG,
                "Error while serializing program JSON for creation on server: " +
                e.getMessage(),
                true);
        }
    }

    private void deleteProgramOnServer(String uuid) {
        Log.d(TAG, "delete program, uuid=" + uuid);

        new AuthenticationManager(new SendToServerTask.ReplyListener() {

            @Override
            public void onRequestFailure(int errorCode, String data) {
                onError("Error deleting culture program: HTTP "
                    + errorCode + ((data != null) ? ", " + data : ""));
            }

            @Override
            public void onReplyFromServer(String data) {
                mainActivity.toastDisplay(TAG, "Program deleted uuid=" + uuid, true);
                programs.remove(uuid);
                updateProgramSpinnerValues("");
            }

            @Override
            public void onError(String error) {
                mainActivity.toastDisplay(TAG, error, true);
            }

        }).POST(config.getServerURL() + config.PROGRAM_DELETE, "{\"uuid\": \"" + uuid +"\"}");
    }

    private void updateProgramOnServer(CultureProgram program) {
        try {
            String programJson = program.toJson().toString();
            new AuthenticationManager(new SendToServerTask.ReplyListener() {

                @Override
                public void onRequestFailure(int errorCode, String data) {
                    onError("Error updating culture program: HTTP "
                        + errorCode + ((data != null) ? ", " + data : ""));
                }

                @Override
                public void onReplyFromServer(String data) {
                    mainActivity.toastDisplay(TAG, "Program updated", true);
                }

                @Override
                public void onError(String error) {
                    mainActivity.toastDisplay(TAG, error, true);
                }

            }).POST(config.getServerURL() + config.PROGRAM_UPDATE, programJson);
        } catch (JSONException e) {
            mainActivity.toastDisplay(
                TAG,
                "Error while serializing program JSON for server update: " +
                e.getMessage(),
                true);
        }
    }

    private void updateProgramSpinnerValues(String selectedUUID) {
        if (programSpinner == null) return;

        List<ProgramItem> items = new ArrayList<>();

        for (Map.Entry<String, String> entry : programs.entrySet()) {
            items.add(new ProgramItem(entry.getKey(), entry.getValue()));
        }

        ArrayAdapter<ProgramItem> adapter = new ArrayAdapter<>(
            mainActivity,
            android.R.layout.simple_spinner_item,
            items
        );

        adapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        );

        mainActivity.runOnUiThread(() -> {
            programSpinner.setAdapter(adapter);

            // Select a specific program is specified
            if (selectedUUID != null && !selectedUUID.isEmpty()) {
                for (int i = 0; i < items.size(); i++) {
                    if (items.get(i).getUUID().equals(selectedUUID)) {
                        programSpinner.setSelection(i);
                        break;
                    }
                }
            }
        });
    }

    private void setupProgramSpinnerListener() {
        programSpinner.setOnItemSelectedListener(
            new AdapterView.OnItemSelectedListener() {

                @Override
                public void onItemSelected(
                    AdapterView<?> parent,
                    View view,
                    int position,
                    long id
                ) {
                    ProgramItem item = (ProgramItem) parent.getItemAtPosition(position);

                    String uuid = item.getUUID();

                    Log.d(TAG, "Spinner selection: position=" + position
                        + ", name=" + item.getName()
                        + ", uuid=" + uuid);

                    if (!uuid.equals(currentProgramUUID)) {
                        currentProgramUUID = uuid;
                        requestProgram(uuid);
                    }
                }

                @Override
                public void onNothingSelected(AdapterView<?> parent) {
                }
            }
        );
    }

    private void requestUUIDListUpdate() {
        new SendToServerTask(new SendToServerTask.ReplyListener() {

            @Override
            public void onRequestFailure(int errorCode, String data) {
                onError("Server error " + errorCode
                    + ((data != null) ? ", " + data : ""));
            }

            @Override
            public void onReplyFromServer(String data) {
                try {
                    Log.i(TAG, "raw HTTP uuid list: " + data);
                    programs.clear();

                    JSONArray uuidList = new JSONArray(data);

                    for (int i = 0; i < uuidList.length(); i++) {
                        JSONObject program = uuidList.getJSONObject(i);

                        String name = program.getString("name");
                        String uuid = program.getString("uuid");

                        programs.put(uuid, name);
                    }

                    Log.i(TAG, "uuid list: " + programs);

                    mainActivity.runOnUiThread(() -> {
                        updateProgramSpinnerValues("");
                    });

                } catch (JSONException e) {
                    onError("Error parsing UUID list: " + e.getMessage());
                }
            }

            @Override
            public void onError(String error) {
                mainActivity.toastDisplay(
                    TAG,
                    "Error fetching culture program UUID list: " + error,
                    true
                );

                programs.clear();
                mainActivity.runOnUiThread(() -> {
                    updateProgramSpinnerValues("");
                });
            }

        }).GET(config.getServerURL() + config.PROGRAM_LIST, new HashMap<>());
    }

    private void requestProgram(String uuid) {
        Log.d(TAG, "Requesting program UUID: " + uuid);

        Map<String, String> params = new HashMap<>();
        params.put("uuid", uuid);

        new SendToServerTask(new SendToServerTask.ReplyListener() {

            @Override
            public void onRequestFailure(int errorCode, String data) {
                onError("Error fetching culture program: HTTP "
                    + errorCode + ((data != null) ? ", " + data : ""));
            }

            @Override
            public void onReplyFromServer(String data) {
                try {
                    JSONObject json = new JSONObject(data);
                    CultureProgram program = CultureProgram.fromJson(json);
                    displayProgram(program);
                } catch (JSONException e) {
                    onError("Error parsing culture program: " + e.getMessage());
                }
            }

            @Override
            public void onError(String error) {
                mainActivity.toastDisplay(TAG, error, true);
            }

        }).GET(config.getServerURL() + config.PROGRAM_GET, params);
    }
}
