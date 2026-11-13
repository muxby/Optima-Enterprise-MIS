package optima.ui;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;

import optima.controller.PettyCashController;
import optima.model.Department;
import optima.model.PettyCashFund;
import optima.model.PettyCashTransaction;
import optima.model.UserAccount;
import optima.model.enums.TransactionType;
import optima.service.FormData;
import optima.service.OperationResult;
import optima.service.ValidationResult;

/** Boundary of UC-11 Record Petty Cash Transaction. */
public class PettyCashView extends BaseView {
    private PettyCashController controller;
    private final Label balance = new Label();
    private final Label balanceNote = Ui.note("");
    private final ComboBox<TransactionType> type = Ui.combo("Select type");
    private final DatePicker date = Ui.datePicker(LocalDate.now());
    private final TextField amount = new TextField();
    private final ComboBox<String> category = Ui.combo("Select category");
    private final ComboBox<Department> department = Ui.combo("Select department");
    private final TextField payee = new TextField();
    private final TextField description = new TextField();
    private final TextField billReference = new TextField();
    private final TableView<PettyCashTransaction> recent = new Ui.Cols<PettyCashTransaction>()
            .add("Voucher", PettyCashTransaction::getVoucherNumber)
            .add("Date", PettyCashTransaction::getEntryDate)
            .add("Type", PettyCashTransaction::getTransactionType)
            .add("Amount", PettyCashTransaction::getAmount)
            .add("Category", PettyCashTransaction::getCategory)
            .add("Department", t -> t.getDepartmentCharged())
            .add("Payee", PettyCashTransaction::getPayeeName)
            .add("Balance after", PettyCashTransaction::getBalanceAfter)
            .add("By", t -> t.getRecordedBy()).build("No transactions yet");
    private final GridPane form = Ui.form();
    private boolean validated;

    public PettyCashView(UserAccount user) {
        super("Petty Cash", user);
    }

    @Override
    protected void bindController() {
        controller = new PettyCashController(currentUser);
    }

    @Override
    public void show() {
        balance.getStyleClass().add("big-figure");
        amount.setPromptText("For example 1500");
        payee.setPromptText("Who receives the money");
        billReference.setPromptText("Bill or receipt number");
        type.setOnAction(e -> {
            if (type.getValue() != null) {
                clearMessage();
                chooseNewTransactionAndType(type.getValue());
            }
        });
        Button reverse = button("Reverse selected transaction", this::reverse);
        reverse.setVisible(controller.canReverse());
        reverse.setManaged(controller.canReverse());
        setContent(Ui.section("Fund", new HBox(24, balance), balanceNote),
                Ui.section("New transaction", form, Ui.bar(primary("Record transaction", this::record))),
                Ui.section("Recent transactions", recent, Ui.bar(reverse)));
        openPettyCashModule();
        attempt(() -> {
            type.getItems().setAll(controller.getAllowedTypes());
            type.setValue(TransactionType.DISBURSEMENT);
            chooseNewTransactionAndType(TransactionType.DISBURSEMENT);
        });
    }

    public void openPettyCashModule() {
        attempt(() -> {
            PettyCashFund fund = controller.openPettyCashModule();
            balance.setText("Balance  " + Ui.money(fund.getCurrentBalance()));
            balance.getStyleClass().remove("figure-alert");
            if (fund.isBelowThreshold()) {
                balance.getStyleClass().add("figure-alert");
            }
            balanceNote.setText("Float limit " + Ui.money(fund.getFloatLimit()) + "   |   Single payment limit "
                    + Ui.money(fund.getSingleTransactionLimit()) + "   |   Low-balance alert below "
                    + Ui.money(fund.getLowBalanceThreshold()));
            recent.getItems().setAll(controller.getRecentTransactions());
        });
    }

    /** Lays out the form for the chosen type: a replenishment needs only date, amount and description. */
    public void chooseNewTransactionAndType(TransactionType type) {
        attempt(() -> {
            FormData data = controller.chooseNewTransactionAndType(type);
            List<String> categories = data.list("categories");
            List<Department> departments = data.list("departments");
            category.getItems().setAll(categories);
            department.getItems().setAll(departments);
            form.getChildren().clear();
            Ui.row(form, "Type", this.type);
            Ui.row(form, "Date", date);
            Ui.row(form, "Amount (PKR)", amount);
            if (type == TransactionType.DISBURSEMENT) {
                Ui.row(form, "Category", category);
                Ui.row(form, "Department charged", department);
                Ui.row(form, "Payee", payee);
                Ui.row(form, "Bill / receipt no.", billReference);
            }
            Ui.row(form, "Description", description);
            validated = false;
        });
    }

    private void record() {
        Department d = department.getValue();
        BigDecimal value = Ui.decimal(amount.getText());
        enterTransaction(date.getValue(), value, category.getValue(), d == null ? null : d.getDepartmentName(),
                payee.getText(), description.getText(), billReference.getText());
        if (validated && confirm("Record this " + Ui.fmt(type.getValue()).toLowerCase() + "?",
                Ui.money(value) + " on " + Ui.fmt(date.getValue())
                        + (type.getValue() == TransactionType.DISBURSEMENT ? " to " + payee.getText().trim() + " (" + d + ")" : "")
                        + "\nBalance after: " + Ui.money(controller.getResultingBalance()))) {
            confirmTransaction();
        }
    }

    public void enterTransaction(LocalDate date, BigDecimal amount, String category, String department, String payee,
                                 String description, String billReference) {
        validated = false;
        attempt(() -> {
            ValidationResult result = controller.enterTransaction(date, amount, category, department, payee, description,
                    billReference);
            displayResult(result);
            validated = result.isValid();
        });
    }

    public void confirmTransaction() {
        attempt(() -> {
            OperationResult result = controller.confirmTransaction();
            displayResult(result);
            if (result.isSuccess()) {
                amount.clear();
                payee.clear();
                description.clear();
                billReference.clear();
                openPettyCashModule();
                ok(voucherMessage(result));
            }
        });
    }

    private String voucherMessage(OperationResult result) {
        String file = (String) result.get("file");
        String voucher = Boolean.TRUE.equals(result.get("printed")) ? " The voucher was sent to the printer."
                : file != null ? " Voucher saved as PDF: " + file : " The voucher could not be saved: " + result.get("printError");
        if (file != null) {
            Ui.openFile(file);
        }
        return "Voucher " + result.getReference() + " recorded. New balance " + Ui.money(result.get("newBalance")) + "."
                + (Boolean.TRUE.equals(result.get("lowBalance")) ? " The balance is low." : "") + voucher;
    }

    private void reverse() {
        PettyCashTransaction t = recent.getSelectionModel().getSelectedItem();
        if (t == null) {
            showError("Select the transaction to reverse.");
            return;
        }
        String reason = Dialogs.get().prompt(title, "Reverse voucher " + t.getVoucherNumber() + " ("
                + Ui.fmt(t.getTransactionType()) + " of " + Ui.money(t.getAmount()) + ")? Enter the reason:");
        if (reason == null) {
            return;
        }
        OperationResult result = controller.reverseTransaction(t.getVoucherNumber(), reason);
        displayResult(result);
        if (result.isSuccess()) {
            openPettyCashModule();
            ok(voucherMessage(result) + " (reversal of " + t.getVoucherNumber() + ")");
        }
    }
}
