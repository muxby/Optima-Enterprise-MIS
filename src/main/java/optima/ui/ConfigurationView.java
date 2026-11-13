package optima.ui;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import optima.controller.ConfigurationController;
import optima.model.ConfigHistory;
import optima.model.SettingChange;
import optima.model.SystemConfig;
import optima.model.UserAccount;
import optima.model.enums.ChangeAction;
import optima.service.OperationResult;
import optima.service.ValidationResult;

/** Boundary of UC-02 Configure System Settings. */
public class ConfigurationView extends BaseView {
    private ConfigurationController controller;
    private final ComboBox<String> groups = Ui.combo("Select a group");
    private final GridPane settingsGrid = Ui.form();
    private final Map<SystemConfig, TextField> valueFields = new LinkedHashMap<>();
    private final Map<SystemConfig, CheckBox> retireBoxes = new LinkedHashMap<>();
    private final TextField newKey = new TextField();
    private final TextField newValue = new TextField();
    private final TextField reason = new TextField();
    private final TableView<ConfigHistory> history = new Ui.Cols<ConfigHistory>()
            .add("Changed", ConfigHistory::getChangedAt)
            .add("Setting", ConfigHistory::getConfigKey)
            .add("Previous value", ConfigHistory::getPreviousValue)
            .add("New value", ConfigHistory::getNewValue)
            .add("By", h -> h.getChangedBy())
            .add("Reason", ConfigHistory::getChangeReason).build("No settings have been changed yet");
    private boolean validated;

    public ConfigurationView(UserAccount user) {
        super("Configuration", user);
    }

    @Override
    protected void bindController() {
        controller = new ConfigurationController(currentUser);
    }

    @Override
    public void show() {
        groups.setOnAction(e -> {
            if (groups.getValue() != null) {
                clearMessage();
                selectSettingsGroup(groups.getValue());
            }
        });
        newKey.setPromptText("Name, for example ROUTING.Security");
        newKey.setPrefWidth(280);
        newValue.setPromptText("Value");
        newValue.setPrefWidth(280);
        reason.setPromptText("Why are you changing this? (kept in the history)");
        reason.setPrefWidth(568);
        setContent(Ui.section("Settings", Ui.bar(new Label("Group"), groups), settingsGrid,
                        Ui.bar(new Label("Add a setting"), newKey, newValue),
                        Ui.bar(new Label("Reason"), reason),
                        Ui.bar(primary("Save changes", this::save), button("Discard changes", this::selectNextGroupOrFinish)),
                        Ui.note("ROUTING.<category> settings are the request categories; the value is the department "
                                + "that handles them. TARGET.<priority> is the target response time in hours.")),
                Ui.section("Change history", history));
        openConfiguration();
        if (!groups.getItems().isEmpty()) {
            groups.setValue(groups.getItems().get(0));
            selectSettingsGroup(groups.getValue());
        }
    }

    public void openConfiguration() {
        attempt(() -> {
            Map<String, List<SystemConfig>> current = controller.openConfiguration();
            List<String> names = new ArrayList<>(List.of("Organisation", "Facilities", "Requests", "Attendance", "Finance"));
            for (String g : current.keySet()) {
                if (!names.contains(g)) {
                    names.add(g);
                }
            }
            groups.getItems().setAll(names);
            history.getItems().setAll(controller.getRecentHistory());
        });
    }

    public void selectSettingsGroup(String group) {
        attempt(() -> {
            settingsGrid.getChildren().clear();
            valueFields.clear();
            retireBoxes.clear();
            int r = 0;
            for (SystemConfig c : controller.selectSettingsGroup(group)) {
                TextField value = new TextField(c.getConfigValue());
                value.setPrefWidth(420);
                CheckBox retire = new CheckBox("Retire");
                Label key = new Label(c.getConfigKey());
                key.getStyleClass().add("form-label");
                settingsGrid.add(key, 0, r);
                settingsGrid.add(value, 1, r);
                settingsGrid.add(Ui.note(expects(c.getDataType())), 2, r);
                settingsGrid.add(retire, 3, r++);
                valueFields.put(c, value);
                retireBoxes.put(c, retire);
            }
            if (valueFields.isEmpty()) {
                settingsGrid.add(Ui.note("This group has no settings yet. Add one below."), 0, 0);
            }
            newKey.clear();
            newValue.clear();
            validated = false;
        });
    }

    private static String expects(String dataType) {
        switch (dataType) {
            case "INT":
                return "whole number";
            case "DECIMAL":
                return "amount";
            case "TIME":
                return "time, HH:MM";
            case "TIME_RANGE":
                return "HH:MM-HH:MM";
            case "LIST":
                return "comma-separated list";
            default:
                return "text";
        }
    }

    private List<SettingChange> additions() {
        List<SettingChange> list = new ArrayList<>();
        if (!newKey.getText().isBlank() || !newValue.getText().isBlank()) {
            list.add(new SettingChange(newKey.getText().trim(), newValue.getText().trim(), ChangeAction.ADD));
        }
        return list;
    }

    private List<SettingChange> changes() {
        List<SettingChange> list = new ArrayList<>();
        valueFields.forEach((c, field) -> {
            if (!retireBoxes.get(c).isSelected() && !field.getText().trim().equals(c.getConfigValue())) {
                list.add(new SettingChange(c.getConfigKey(), field.getText().trim(), ChangeAction.EDIT));
            }
        });
        return list;
    }

    private List<SettingChange> retirements() {
        List<SettingChange> list = new ArrayList<>();
        retireBoxes.forEach((c, box) -> {
            if (box.isSelected()) {
                list.add(new SettingChange(c.getConfigKey(), null, ChangeAction.RETIRE));
            }
        });
        return list;
    }

    /** Validates every edit, shows what will change, then saves. */
    private void save() {
        if (groups.getValue() == null) {
            showError("Select a settings group first.");
            return;
        }
        List<SettingChange> add = additions();
        List<SettingChange> edit = changes();
        List<SettingChange> retire = retirements();
        editSettings(add, edit, retire);
        if (!validated) {
            return;
        }
        StringBuilder summary = new StringBuilder();
        for (SettingChange c : add) {
            summary.append("Add  ").append(c.getConfigKey()).append(" = ").append(c.getNewValue()).append('\n');
        }
        for (SettingChange c : edit) {
            summary.append("Change  ").append(c.getConfigKey()).append(" to ").append(c.getNewValue()).append('\n');
        }
        for (SettingChange c : retire) {
            summary.append("Retire  ").append(c.getConfigKey()).append('\n');
        }
        if (confirm("Save these changes to " + groups.getValue() + "?", summary.toString())) {
            confirmChanges();
        }
    }

    public void editSettings(List<SettingChange> additions, List<SettingChange> changes, List<SettingChange> retirements) {
        validated = false;
        attempt(() -> {
            ValidationResult result = controller.editSettings(additions, changes, retirements);
            displayResult(result);
            validated = result.isValid();
        });
    }

    public void confirmChanges() {
        attempt(() -> {
            controller.setChangeReason(reason.getText());
            OperationResult result = controller.confirmChanges();
            displayResult(result);
            if (result.isSuccess()) {
                history.getItems().setAll(controller.getRecentHistory());
                selectSettingsGroup(groups.getValue());
                reason.clear();
                ok(result.get("changes") + " setting(s) saved. The history and the audit log were updated.");
            }
        });
    }

    /** Drops unsaved edits and reloads the selected group. */
    public void selectNextGroupOrFinish() {
        attempt(() -> {
            controller.selectNextGroupOrFinish();
            if (groups.getValue() != null) {
                selectSettingsGroup(groups.getValue());
            }
            hint("Unsaved edits were discarded.");
        });
    }
}
