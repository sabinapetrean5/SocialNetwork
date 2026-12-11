package ui;

import domain.User;
import dto.report.FriendSuggestion;
import dto.report.HistoryEntry;
import dto.report.MonthStat;
import dto.report.RequestStatusStat;
import dto.report.UserStat;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import service.ReportService;
import utils.MessageAlert;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Displays the four reports for the selected user and calculates them on demand.
 */
public class ReportController {
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    @FXML private Label currentUserLabel;

    @FXML private DatePicker fromDate;
    @FXML private DatePicker toDate;
    @FXML private TableView<HistoryEntry> historyTable;
    @FXML private TableColumn<HistoryEntry, String> historyDateColumn;
    @FXML private TableColumn<HistoryEntry, String> historyTypeColumn;
    @FXML private TableColumn<HistoryEntry, String> historyUserColumn;
    @FXML private TableColumn<HistoryEntry, String> historyStatusColumn;

    @FXML private Spinner<Integer> topN;
    @FXML private TableView<UserStat> topTable;
    @FXML private TableColumn<UserStat, String> topNameColumn;
    @FXML private TableColumn<UserStat, Long> topCountColumn;

    @FXML private TableView<FriendSuggestion> suggestionTable;
    @FXML private TableColumn<FriendSuggestion, String> suggestionNameColumn;
    @FXML private TableColumn<FriendSuggestion, Long> mutualCountColumn;

    @FXML private PieChart statusChart;
    @FXML private BarChart<String, Number> monthChart;
    @FXML private Label statusSummary;

    private ReportService reportService;
    private User currentUser;

    /**
     * Initializes the table columns and controls after loading the FXML.
     */
    @FXML
    private void initialize() {
        fromDate.setEditable(false);
        toDate.setEditable(false);
        topN.setValueFactory(
                new SpinnerValueFactory.IntegerSpinnerValueFactory(1, Integer.MAX_VALUE, 5));
        topN.setEditable(false);

        bindColumn(historyDateColumn, e -> e.date().format(DATE_FORMAT));
        bindColumn(historyTypeColumn, HistoryEntry::type);
        bindColumn(historyUserColumn, e -> e.otherUser().toString());
        bindColumn(historyStatusColumn, e -> e.status() == null
                ? "-" : e.status().name());

        bindColumn(topNameColumn, e -> e.user().toString());
        bindColumn(topCountColumn, UserStat::friendCount);
        bindColumn(suggestionNameColumn, e -> e.user().toString());
        bindColumn(mutualCountColumn, FriendSuggestion::mutualFriends);

        historyTable.setPlaceholder(new Label("No history to display."));
        topTable.setPlaceholder(new Label("No users to display."));
        suggestionTable.setPlaceholder(new Label("No suggestions to display."));
    }

    /**
     * Injects the service and selected user into the report window.
     *
     * @param reportService the report service
     * @param currentUser the selected user
     */
    public void setContext(ReportService reportService, User currentUser) {
        this.reportService = reportService;
        this.currentUser = currentUser;
        currentUserLabel.setText(currentUser == null
                ? "No user selected (Top users is available for everyone)."
                : "Current user: " + currentUser);
    }

    /**
     * Loads R1 for the selected period, after validating both dates.
     */
    @FXML
    private void onHistory() {
        historyTable.getItems().clear();
        if (!hasCurrentUser()) {
            return;
        }
        LocalDate from = fromDate.getValue();
        LocalDate to = toDate.getValue();

        if (from == null || to == null || from.isAfter(to)) {
            MessageAlert.showWarning("Select a valid period: From must not be after To.");
            return;
        }
        loadTable(historyTable, () -> reportService.history(currentUser.getId(), from, to),
                "No activity in the selected period.");
    }

    /**
     * Loads R2 for the value selected in the spinner.
     */
    @FXML
    private void onTopUsers() {
        loadTable(topTable, () -> reportService.topUsers(topN.getValue()),
                "No users found.");
    }

    /**
     * Loads R3 for the selected user.
     */
    @FXML
    private void onSuggestions() {
        suggestionTable.getItems().clear();
        if (hasCurrentUser()) {
            loadTable(suggestionTable,
                    () -> reportService.suggestions(currentUser.getId()),
                    "No friend suggestions for this user.");
        }
    }

    /**
     * Loads R4 and constructs the pie chart and chronological bar chart.
     */
    @FXML
    private void onStatistics() {
        statusChart.getData().clear();
        monthChart.getData().clear();
        statusSummary.setText("");
        if (!hasCurrentUser()) {
            return;
        }

        try {
            List<RequestStatusStat> statuses =
                    reportService.requestsByStatus(currentUser.getId());
            List<MonthStat> months =
                    reportService.friendshipsPerMonth(currentUser.getId());

            statusSummary.setText(statuses.stream()
                    .map(s -> s.status().name() + ": " + s.count())
                    .collect(Collectors.joining("   |   ")));

            statusChart.setData(FXCollections.observableArrayList(
                    statuses.stream()
                            .filter(s -> s.count() > 0)
                            .map(s -> new PieChart.Data(
                                    s.status().name() + " (" + s.count() + ")", s.count()))
                            .collect(Collectors.toList())));

            XYChart.Series<String, Number> series = new XYChart.Series<>();
            series.setName("New friendships");
            series.setData(FXCollections.observableArrayList(
                    months.stream()
                            .map(m -> new XYChart.Data<String, Number>(
                                    m.month().toString(), m.count()))
                            .collect(Collectors.toList())));
            monthChart.getData().setAll(List.of(series));

            boolean noRequests = statuses.stream().allMatch(s -> s.count() == 0);
            if (noRequests && months.isEmpty()) {
                MessageAlert.showInformation("No requests or friendships for this user.");
            } else if (noRequests) {
                MessageAlert.showInformation("No friend requests for this user.");
            } else if (months.isEmpty()) {
                MessageAlert.showInformation("No friendships for this user.");
            }
        } catch (RuntimeException e) {
            MessageAlert.showError(e.getMessage());
        }
    }

    /**
     * Checks that a user was selected before a user-specific report is run.
     *
     * @return true when a user is selected
     */
    private boolean hasCurrentUser() {
        if (currentUser == null) {
            MessageAlert.showWarning("Select a user in the Users tab first.");
            return false;
        }
        return true;
    }

    /**
     * Loads the report result into a table and reports empty results or errors.
     *
     * @param table the report table
     * @param query the report operation
     * @param emptyMessage message for an empty report
     * @param <T> the result record type
     */
    private <T> void loadTable(TableView<T> table, Supplier<List<T>> query,
                               String emptyMessage) {
        table.getItems().clear();
        try {
            List<T> rows = query.get();
            table.setItems(FXCollections.observableArrayList(rows));
            if (rows.isEmpty()) {
                MessageAlert.showInformation(emptyMessage);
            }
        } catch (RuntimeException e) {
            MessageAlert.showError(e.getMessage());
        }
    }

    /**
     * Binds a table column to a record accessor without reflective property lookup.
     *
     * @param column the table column
     * @param getter the value extractor
     * @param <T> the record type
     * @param <V> the cell value type
     */
    private <T, V> void bindColumn(TableColumn<T, V> column, Function<T, V> getter) {
        column.setCellValueFactory(cell ->
                new ReadOnlyObjectWrapper<>(getter.apply(cell.getValue())));
    }
}
