module SocialNetworkApp {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;

    opens ui to javafx.fxml;
    opens domain to javafx.base;

    exports ui;
}
