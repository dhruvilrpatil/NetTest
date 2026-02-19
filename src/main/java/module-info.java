module com.nettest {
    requires javafx.controls;
    requires javafx.fxml;

    opens com.nettest to javafx.fxml;
    exports com.nettest;
}
