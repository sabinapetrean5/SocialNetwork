
package ui;

import domain.FriendRequest;
import domain.FriendRequestStatus;
import domain.User;
import exceptions.RepositoryException;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import service.FriendRequestService;
import utils.MessageAlert;
import utils.observer.Observer;
import validation.ValidationException;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Controls friend requests for the currently selected user.
 *
 * <p>Allows sending, approving and rejecting requests.
 * Observes FriendRequestService to refresh the interface
 * when request data changes.</p>
 */
public class FriendRequestController implements Observer {

    @FXML
    private TableView<FriendRequest> requestsTable;

    @FXML
    private TableColumn<FriendRequest, Long> idColumn;

    @FXML
    private TableColumn<FriendRequest, String> senderColumn;

    @FXML
    private TableColumn<FriendRequest, String> receiverColumn;

    @FXML
    private TableColumn<FriendRequest, String> statusColumn;

    @FXML
    private TableColumn<FriendRequest, String> dateColumn;

    @FXML
    private Label currentUserLabel;

    @FXML
    private TextField receiverIdField;

    @FXML
    private Button sendButton;

    @FXML
    private Button approveButton;

    @FXML
    private Button rejectButton;

    private FriendRequestService friendRequestService;

    private User currentUser;

    private final ObservableList<FriendRequest> requests =
            FXCollections.observableArrayList();

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /**
     * Initializes the table columns and selection listener.
     */
    @FXML
    private void initialize() {

        idColumn.setCellValueFactory(data ->
                new ReadOnlyObjectWrapper<>(
                        data.getValue().getId()
                )
        );

        senderColumn.setCellValueFactory(data -> {

            User sender = data.getValue().getSender();

            return new ReadOnlyStringWrapper(
                    sender.getFirstName() + " "
                            + sender.getLastName()
                            + " (ID: " + sender.getId() + ")"
            );
        });

        receiverColumn.setCellValueFactory(data -> {

            User receiver = data.getValue().getReceiver();

            return new ReadOnlyStringWrapper(
                    receiver.getFirstName() + " "
                            + receiver.getLastName()
                            + " (ID: " + receiver.getId() + ")"
            );
        });

        statusColumn.setCellValueFactory(data ->
                new ReadOnlyStringWrapper(
                        data.getValue().getStatus().name()
                )
        );

        dateColumn.setCellValueFactory(data ->
                new ReadOnlyStringWrapper(
                        data.getValue().getRequestDate()
                                .format(DATE_FORMAT)
                )
        );

        requestsTable.setItems(requests);

        requestsTable.getSelectionModel()
                .selectedItemProperty()
                .addListener((observable, oldRequest, newRequest) ->
                        updateButtons()
                );

        clearView();
    }

    /**
     * Sets the service and registers this controller
     * as an observer.
     *
     * @param friendRequestService service managing requests
     */
    public void setFriendRequestService(
            FriendRequestService friendRequestService) {

        if (friendRequestService == null) {
            throw new IllegalArgumentException(
                    "Friend request service cannot be null."
            );
        }

        if (this.friendRequestService != null) {
            this.friendRequestService.removeObserver(this);
        }

        this.friendRequestService = friendRequestService;
        this.friendRequestService.addObserver(this);

        loadRequests();
    }

    /**
     * Sets the currently selected user.
     *
     * @param user selected user or null
     */
    public void setCurrentUser(User user) {

        boolean changed =
                currentUser == null
                        ? user != null
                        : user == null
                        || !currentUser.getId().equals(user.getId());

        currentUser = user;

        if (changed) {
            requestsTable.getSelectionModel().clearSelection();
            receiverIdField.clear();
        }

        loadRequests();
    }

    /**
     * Refreshes the request table after data changes.
     */
    @Override
    public void update() {

        if (Platform.isFxApplicationThread()) {
            loadRequests();
        } else {
            Platform.runLater(this::loadRequests);
        }
    }

    /**
     * Loads requests received by the current user.
     */
    private void loadRequests() {

        if (currentUser == null || friendRequestService == null) {
            clearView();
            return;
        }

        try {
            currentUserLabel.setText(
                    "Requests received by "
                            + currentUser.getFirstName()
                            + " "
                            + currentUser.getLastName()
            );

            List<FriendRequest> receivedRequests =
                    friendRequestService.getReceivedRequests(
                            currentUser.getId()
                    );

            requests.setAll(receivedRequests);

            updateButtons();

        } catch (ValidationException e) {
            MessageAlert.showError(e.getMessage());

        } catch (RepositoryException e) {
            MessageAlert.showError(e.getMessage());

        } catch (IllegalArgumentException e) {
            MessageAlert.showError(e.getMessage());
        }
    }

    /**
     * Sends a friend request from the current user
     * to the specified receiver.
     */
    @FXML
    private void handleSendRequest() {

        if (currentUser == null) {
            MessageAlert.showError(
                    "Please select a user in the Users tab."
            );
            return;
        }

        try {
            Long receiverId = parseReceiverId();

            friendRequestService.sendRequest(
                    currentUser.getId(),
                    receiverId
            );

            receiverIdField.clear();

            MessageAlert.showInformation(
                    "Friend request sent successfully."
            );

        } catch (ValidationException e) {
            MessageAlert.showError(e.getMessage());

        } catch (RepositoryException e) {
            MessageAlert.showError(e.getMessage());

        } catch (IllegalArgumentException e) {
            MessageAlert.showError(e.getMessage());
        }
    }

    /**
     * Approves the selected pending friend request.
     */
    @FXML
    private void handleApprove() {

        FriendRequest selected =
                requestsTable.getSelectionModel().getSelectedItem();

        if (currentUser == null || selected == null) {
            MessageAlert.showError(
                    "Please select a received friend request."
            );
            return;
        }

        try {
            boolean approved =
                    friendRequestService.approveRequest(
                            selected.getId(),
                            currentUser.getId()
                    );

            if (approved) {
                MessageAlert.showInformation(
                        "Friend request approved successfully."
                );
            } else {
                MessageAlert.showError(
                        "The request could not be approved. "
                                + "It may have already been processed."
                );
            }

        } catch (ValidationException e) {
            MessageAlert.showError(e.getMessage());

        } catch (RepositoryException e) {
            MessageAlert.showError(e.getMessage());

        } catch (IllegalArgumentException e) {
            MessageAlert.showError(e.getMessage());
        }
    }

    /**
     * Rejects the selected pending friend request.
     */
    @FXML
    private void handleReject() {

        FriendRequest selected =
                requestsTable.getSelectionModel().getSelectedItem();

        if (currentUser == null || selected == null) {
            MessageAlert.showError(
                    "Please select a received friend request."
            );
            return;
        }

        try {
            boolean rejected =
                    friendRequestService.rejectRequest(
                            selected.getId(),
                            currentUser.getId()
                    );

            if (rejected) {
                MessageAlert.showInformation(
                        "Friend request rejected successfully."
                );
            } else {
                MessageAlert.showError(
                        "The request could not be rejected. "
                                + "It may have already been processed."
                );
            }

        } catch (ValidationException e) {
            MessageAlert.showError(e.getMessage());

        } catch (RepositoryException e) {
            MessageAlert.showError(e.getMessage());

        } catch (IllegalArgumentException e) {
            MessageAlert.showError(e.getMessage());
        }
    }

    /**
     * Parses and validates the receiver identifier.
     *
     * @return positive receiver identifier
     */
    private Long parseReceiverId() {

        String text = receiverIdField.getText().trim();

        if (text.isEmpty()) {
            throw new IllegalArgumentException(
                    "Receiver ID is required."
            );
        }

        try {
            long id = Long.parseLong(text);

            if (id <= 0) {
                throw new IllegalArgumentException(
                        "Receiver ID must be positive."
                );
            }

            return id;

        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Receiver ID must be a valid number."
            );
        }
    }

    /**
     * Enables response buttons only for pending requests
     * received by the current user.
     */
    private void updateButtons() {

        boolean hasCurrentUser = currentUser != null;

        sendButton.setDisable(!hasCurrentUser);

        FriendRequest selected =
                requestsTable.getSelectionModel().getSelectedItem();

        boolean canRespond =
                hasCurrentUser
                        && selected != null
                        && selected.getStatus()
                        == FriendRequestStatus.PENDING
                        && currentUser.getId().equals(
                        selected.getReceiver().getId()
                );

        approveButton.setDisable(!canRespond);
        rejectButton.setDisable(!canRespond);
    }

    /**
     * Clears the interface when no user is selected.
     */
    private void clearView() {

        requests.clear();

        if (currentUserLabel != null) {
            currentUserLabel.setText(
                    "Select a user in the Users tab."
            );
        }

        if (receiverIdField != null) {
            receiverIdField.clear();
        }

        if (sendButton != null
                && approveButton != null
                && rejectButton != null) {

            updateButtons();
        }
    }
}
