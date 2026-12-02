package optima.adapter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import optima.dao.DatabaseConnection;
import optima.model.Attendance;

/**
 * GRASP Protected Variations: adapter for the biometric attendance device.
 * No physical device is part of this project, so this adapter SIMULATES the device: it records
 * the enrolment mapping in memory and acknowledges it. Replace the two method bodies with the
 * vendor SDK calls (mapEnrolmentId / punch download) to connect a real device.
 */
public class BiometricDeviceAdapter implements IBiometricAdapter {
    private static final Map<String, String> ENROLMENTS = new LinkedHashMap<>();

    private final String deviceAddress;
    private final int syncIntervalMin = 15;

    public BiometricDeviceAdapter() {
        this.deviceAddress = DatabaseConnection.getInstance().getProperty("biometric.address", "simulated");
    }

    @Override
    public boolean linkEmployee(String biometricId, String employeeId) {
        if (biometricId == null || biometricId.isBlank() || employeeId == null) {
            return false;
        }
        return mapEnrolmentId(biometricId, employeeId);
    }

    /** UC04 SD operation: maps the biometric enrolment ID to the employee record. */
    public boolean mapEnrolmentId(String biometricId, String employeeId) {
        ENROLMENTS.put(biometricId, employeeId);
        return true;
    }

    @Override
    public List<Attendance> fetchPunches(LocalDate date) {
        return new ArrayList<>(); // the simulated device holds no punches
    }

    public String getDeviceAddress() {
        return deviceAddress;
    }

    public int getSyncIntervalMin() {
        return syncIntervalMin;
    }
}
