module com.nettest {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.net.http;

    opens com.nettest to javafx.fxml;
    exports com.nettest;
}
