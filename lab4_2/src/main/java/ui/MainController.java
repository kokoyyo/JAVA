package ui;

import airlineSystem.AirlineSystem;
import exception.*;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import model.Corporate;
import model.FlightTicket;
import model.Option;
import model.User;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

public class MainController {
    @FXML private TableView<FlightTicket> flightTicketTableView;
    @FXML private TableColumn<FlightTicket, Void> numberCol;
    @FXML private TableColumn<FlightTicket, String> emailCol;
    @FXML private TableColumn<FlightTicket, String> phoneCol;
    @FXML private TableColumn<FlightTicket, String> namePassenger;
    @FXML private TableColumn<FlightTicket, String> typeOfPass;
    @FXML private TableColumn<FlightTicket, String> rate;
    @FXML private TableColumn<FlightTicket, Double> finalPrice;
    @FXML private TableColumn<FlightTicket, String> options;
    @FXML private TableColumn<FlightTicket, Boolean> isPaid;
    @FXML private TextField payEmailField;
    @FXML private TextField emailField;
    @FXML private TextField phoneField;
    @FXML private TextField nameField;
    @FXML private ComboBox<String> typeField;
    @FXML private ComboBox<String> rateField;
    @FXML private TextField finalPriceField;
    @FXML private TextField optionsField;
    @FXML private TextField licensesField;
    @FXML private CheckBox additionalBaggageOpt;
    @FXML private CheckBox luggageOpt;
    @FXML private Label totalPassengerLabel;
    @FXML private Label totalRevenueLabel;
    private AirlineSystem airlineSystem;
    private final ObservableList<FlightTicket> tableData = FXCollections.observableArrayList();
    public void setAirlineSystem(AirlineSystem airlineSystem){
        this.airlineSystem=airlineSystem;
        flightTicketTableView.setStyle("-fx-background-color: #FDFBF7; -fx-border-color: #D6E4F0;");
        refreshData();
    }
    @FXML
    public void initialize(){
        typeField.setItems(FXCollections.observableArrayList("USER", "CORPORATE"));
        typeField.setValue("USER");
        rateField.setItems(FXCollections.observableArrayList("ECONOMY", "COMFORT", "BUSINESS"));
        rateField.setValue("ECONOMY");
        typeField.valueProperty().addListener((obs, oldVal, newVal) -> {
            boolean isCorp = "CORPORATE".equals(newVal);
            licensesField.setDisable(!isCorp);
            if (!isCorp) licensesField.setText("1");
        });
        flightTicketTableView.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            if (newSel != null && newSel.getEmail() != null) {
                payEmailField.setText(newSel.getEmail());
            }
        });
        namePassenger.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPassengerName()));
        emailCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEmail()));
        phoneCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPhone()));
        typeOfPass.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue() instanceof Corporate ? "Корпоративная" : "Личная"));
        rate.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRate()));
        finalPrice.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().calculateFinalPrice()));
        options.setCellValueFactory(c -> {
            List<Option> opts = c.getValue().getAddedOption();
            String text = (opts == null || opts.isEmpty())
                    ? "—"
                    : opts.stream().map(Option::getName).collect(Collectors.joining(", "));
            return new SimpleStringProperty(text);
        });
        isPaid.setCellValueFactory(c -> new SimpleBooleanProperty(c.getValue().isPaid()));
        isPaid.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Boolean item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item ? "Оплачено" : "Не оплачено");
                    setStyle(item ? "-fx-text-fill: blue;" : "-fx-text-fill: red;");
                }
            }
        });
        numberCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setText(null);
                } else {
                    setText(String.valueOf(getIndex() + 1));
                }
            }
        });
        flightTicketTableView.setItems(tableData);
    }

    @FXML
    private void handleRegister() {
        try {
            String email = emailField.getText().trim();
            if (email.isEmpty()) {
                throw new InvalidFlightTicketException("Email клиента не может быть пустым!");
            }
            String phone = phoneField.getText().trim();
            String passenger = nameField.getText().trim();
            String type = typeField.getValue();
            String plan = rateField.getValue();
            double basePrice = Double.parseDouble(finalPriceField.getText().trim());
            if (basePrice <= 0) {
                throw new InvalidFlightTicketException("Стоимость билета должна быть больше нуля!");
            }
            FlightTicket ticket;
            LocalDate date = LocalDate.now().plusDays(10);
            double balance = 10000000000.0;
            if ("CORPORATE".equals(type)) {
                int licenses = Integer.parseInt(licensesField.getText().trim());
                ticket = new Corporate(email, passenger, phone, basePrice, plan, date, balance, licenses);
            } else {
                ticket = new User(email, passenger, phone, basePrice, plan, date, balance);
            }

            if (additionalBaggageOpt.isSelected()) ticket.addOption(new Option("БАГАЖ", 5000, 15));
            if (luggageOpt.isSelected()) ticket.addOption(new Option("РУЧНАЯ КЛАДЬ", 2000, 8));
            airlineSystem.registerFlightTicket(email, ticket);

            clearForm();
            refreshData();
            showAlert(Alert.AlertType.INFORMATION, "Успех", "Подписка для " + email + " успешно зарегистрирована!");

        } catch (NumberFormatException e) {
            showAlert(Alert.AlertType.WARNING, "Ошибка ввода", "Проверьте корректность чисел (цена и количество лицензий).");
        } catch (InvalidFlightTicketException | DataAccessException | DepatureDateExpiredException  | InvalidOptionException e) {
            showAlert(Alert.AlertType.ERROR, "Ошибка регистрации", e.getMessage());
        } catch(InvalidEmailException e){
            showAlert(Alert.AlertType.ERROR, "Некорректный email\n. ОБРАЗЕЦ: name@example.ru", e.getMessage());
        }
    }

    @FXML
    private void handlePay() {
        try {
            String email = payEmailField.getText().trim();
            if (email.isEmpty()) {
                showAlert(Alert.AlertType.WARNING, "Внимание", "Выберите клиента в таблице или введите Email.");
                return;
            }
            airlineSystem.processPaymentByEmail(email);
            refreshData();
            showAlert(Alert.AlertType.INFORMATION, "Оплата проведена",
                    "Оплата для " + email + " успешно выполнена. Уведомление отправлено!");
        } catch (FlightTicketNotFoundException | DataAccessException | InsufficientFundsException e) {
            showAlert(Alert.AlertType.ERROR, "Ошибка оплаты", e.getMessage());
        }
        catch (TicketAlreadyPaidException e) {
            showAlert(Alert.AlertType.WARNING, "Билет уже оплачен", e.getMessage());
        }
    }

    private void refreshData() {
        if (airlineSystem == null) return;
        tableData.setAll(airlineSystem.getAllFlightTickets());
        totalPassengerLabel.setText("Активных клиентов: " + airlineSystem.getTotalFlightTickets());
        totalRevenueLabel.setText(String.format("Прогнозируемая выручка: %.2f руб.", airlineSystem.calculateTotalRevenue()));
    }

    private void clearForm() {
        emailField.clear();
        phoneField.clear();
        nameField.clear();
        finalPriceField.clear();
        licensesField.setText("1");
        additionalBaggageOpt.setSelected(false);
        luggageOpt.setSelected(false);
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }


}
