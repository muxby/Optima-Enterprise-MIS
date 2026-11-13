package optima.adapter;

import java.time.LocalDate;
import java.util.List;

import optima.model.Attendance;

/** GRASP Indirection: isolates Optima from the Biometric Attendance System. */
public interface IBiometricAdapter {
    boolean linkEmployee(String biometricId, String employeeId);

    List<Attendance> fetchPunches(LocalDate date);
}
