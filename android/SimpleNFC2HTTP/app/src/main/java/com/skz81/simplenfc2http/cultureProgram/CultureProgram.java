package com.skz81.simplenfc2http.cultureProgram;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.zip.DataFormatException;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class CultureProgram {

    private String uuid;
    private String name;
    private int nb_fertilizers;
    private List<CulturePhase> phases;

    public CultureProgram() {
        this("", "", -1);
    }

    public CultureProgram(String uuid, String name, int nb_fertilizers) {
        setUUID(uuid);
        setName(name);
        this.nb_fertilizers = nb_fertilizers;

        phases = new ArrayList<CulturePhase>();
    }

    public String getUUID() {
        return uuid;
    }

    public void setUUID(String uuid) {
        this.uuid = uuid != null ? uuid : "";
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name != null ? name : "";
    }

    public int getFertilizersCount() {
        return nb_fertilizers;
    }

    public List<CulturePhase> getPhases() {
        return Collections.unmodifiableList(phases);
    }

    public void setPhases(List<CulturePhase> phases) throws DataFormatException {
        if (phases == null) {
            throw new IllegalArgumentException(
                "Phases cannot be null"
            );
        }
        for (CulturePhase phase : phases) {
            // addPhase will validate that phase fertilizers number matches program
            addPhase(phase);
        }
    }

    public int getDurationDays() {
        int duration = 0;

        for (CulturePhase phase : phases) {
            duration += phase.getDurationDays();
        }

        return duration;
    }

    public int getPhaseStartDay(int phaseIndex) {
        if (phaseIndex < 0 || phaseIndex >= phases.size()) {
            throw new IndexOutOfBoundsException(phaseIndex);
        }

        int day = 1;

        for (int i = 0; i < phaseIndex; i++) {
            day += phases.get(i).getDurationDays();
        }

        return day;
    }

    public int getPhaseEndDay(int phaseIndex) {
        return getPhaseStartDay(phaseIndex)
            + phases.get(phaseIndex).getDurationDays() - 1;
    }

    public void addPhase(CulturePhase phase) throws DataFormatException {
        if (phase == null) {
            throw new IllegalArgumentException(
                "Phase cannot be null"
            );
        }
        int nbfert = phase.getFertilizersNb();
        if (nbfert != this.nb_fertilizers) {
            throw new DataFormatException(
                "program: " + this.name +" ; phase: " + phase.getName() +
                "has incorrect fertilizers nb (" + nbfert +
                ", expected: " + this.nb_fertilizers + ")"
            );
        }

        phases.add(phase);
    }

    public void removePhase(int index) {
        phases.remove(index);
    }

    public void movePhase(int fromIndex, int toIndex) {
        if (fromIndex < 0 || fromIndex >= phases.size()
                || toIndex < 0 || toIndex >= phases.size()) {
            throw new IndexOutOfBoundsException("Invalid phase index");
        }

        if (fromIndex == toIndex) {
            return;
        }

        CulturePhase phase = phases.remove(fromIndex);
        phases.add(toIndex, phase);
    }

    public JSONObject toJson() throws JSONException {
        JSONObject json = new JSONObject();

        if (uuid != "") {
            json.put("uuid", uuid);
        }
        if (name != "") {
            json.put("name", name);
        }
        if (nb_fertilizers >= 0) {
            json.put("nb_fertilizers", nb_fertilizers);
        }
        if (phases.size() > 0) {
            JSONArray phasesJson = new JSONArray();
            for (CulturePhase phase : phases) {
                phasesJson.put(phase.toJson());
            }
            json.put("phases", phasesJson);
        }
        return json;
    }

    public static CultureProgram fromJson(JSONObject json)
            throws JSONException {

        String uuid = json.getString("uuid");
        String name = json.getString("name");
        int nb_fertilizers = json.getInt("nb_fertilizers");

        JSONArray phasesJson = json.getJSONArray("phases");

        List<CulturePhase> phases = new ArrayList<>();

        for (int i = 0; i < phasesJson.length(); i++) {
            phases.add(
                    CulturePhase.fromJson(phasesJson.getJSONObject(i))
            );
        }
        CultureProgram program = new CultureProgram(uuid, name, nb_fertilizers);
        try {
            program.setPhases(phases);
        } catch (DataFormatException e) {
            throw new JSONException(e.getMessage());
        }
        return program;
    }
}

// ----------------------------------------------------
// Serialization example :
// ----------------------------------------------------

// try {
//     JSONObject json = cultureProgram.toJson();
//     String jsonString = json.toString();
//
// } catch (JSONException e) {
//     e.printStackTrace();
// }

// ----------------------------------------------------
// Deserialization example
// ----------------------------------------------------

// try {
//     JSONObject json = new JSONObject(jsonString);
//     CultureProgram program = CultureProgram.fromJson(json);
//
// } catch (JSONException | IllegalArgumentException e) {
//     e.printStackTrace();
// }
