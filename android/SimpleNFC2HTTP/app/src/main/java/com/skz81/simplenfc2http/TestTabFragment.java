package com.skz81.simplenfc2http;


import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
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
    private static final int FERTILIZER_COUNT = 3;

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

    public TestTabFragment() {}
    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        mainActivity = (MainActivity) context;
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
            updateProgramOnServer(program);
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

        requestUUIDListUpdate();

        return view;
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
            timeline.setCurrentDay(37);
        });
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

    private void updateProgramSpinnerValues() {
        if (programSpinner == null) return;

        List<String> names = new ArrayList<>(programs.keySet());

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
            mainActivity,
            android.R.layout.simple_spinner_item,
            names
        );

        adapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        );

        programSpinner.setAdapter(adapter);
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
                    String name = (String) parent.getItemAtPosition(position);
                    String uuid = programs.get(name);

                    Log.d(TAG, "Spinner selection: position=" + position
                        + ", name=" + name
                        + ", uuid=" + uuid);

                    if (uuid != null && !uuid.equals(currentProgramUUID)) {
                        currentProgramUUID = uuid;
                        requestProgramUpdate(uuid);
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

                        programs.put(name, uuid);
                    }

                    Log.i(TAG, "uuid list: " + programs);

                    mainActivity.runOnUiThread(() -> {
                        updateProgramSpinnerValues();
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
                    updateProgramSpinnerValues();
                });
            }

        }).GET(config.getServerURL() + config.PROGRAM_LIST, new HashMap<>());
    }

    private void requestProgramUpdate(String uuid) {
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
