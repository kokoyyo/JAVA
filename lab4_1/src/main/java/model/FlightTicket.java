package model;

import java.time.LocalDate;
import exception.DepatureDateExpiredException;
import exception.InvalidFlightTicketException;
import java.util.regex.Pattern;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import lombok.ToString;

@Getter
@SuperBuilder
@ToString
public abstract class FlightTicket {
    private final String passengerName;
    private final Baggage includedBaggage;
    private final double priceOfTicket;
    private final String rate;
    private final LocalDate departureDate;
    private final String phone;
    public double moneyBalance;

    private List<Option> addedOption = new ArrayList<>();

    private static final Pattern EMPTY_PATTERN = Pattern.compile("^\\s*$");

    public FlightTicket(String passengerName, String phone, double priceOfTicket, String rate,
                        LocalDate date, double balance, boolean isCorporate)
            throws DepatureDateExpiredException {
        this(passengerName, phone, priceOfTicket, rate, date, balance,
                isCorporate ? Baggage.builder().name("Базовый багаж").weight(0.0).build()
                        : Baggage.builder().name("Базовый багаж").weight(23.0).build());
    }

    public FlightTicket(String passengerName, String phone, double priceOfTicket, String rate,
                        LocalDate date, double balance, Baggage baggage)
            throws DepatureDateExpiredException {
        if (passengerName == null || EMPTY_PATTERN.matcher(passengerName).matches()) {
            throw new InvalidFlightTicketException("Имя владельца билета не может быть пустым! Передано [" + passengerName + "]");
        }
        if (priceOfTicket < 0) {
            throw new InvalidFlightTicketException("Стоимость билета должна быть больше нуля! Передано: " + priceOfTicket);
        }
        if (phone == null || !phone.matches("(\\+7|8)\\d{10}")) {
            throw new InvalidFlightTicketException("Неверный формат телефона: " + phone);
        }
        if (balance < 0) {
            throw new InvalidFlightTicketException("Баланс не может быть отрицательным.");
        }
        LocalDate today = LocalDate.now();
        if (date.isBefore(today)) {
            throw new DepatureDateExpiredException("Дата вылета прошла.");
        }
        if (date.isAfter(today.plusYears(1))) {
            throw new IllegalArgumentException("Доступные даты вылета до " + today.plusDays(364));
        }

        this.passengerName = passengerName;
        this.phone = phone;
        this.priceOfTicket = priceOfTicket;
        this.rate = (rate != null) ? rate.toUpperCase() : "ECONOMY";
        this.departureDate = date;
        this.moneyBalance = balance;
        this.includedBaggage = (baggage != null) ? baggage : Baggage.builder().name("Базовый багаж").weight(0.0).build();

        // НЕ инициализируем addedOption здесь! Оно уже инициализировано в объявлении.
    }

    public abstract double calculateFinalPrice();

    public void addOption(Option option) {
        if (option == null) {
            throw new IllegalArgumentException("Нельзя добавить пустую опцию!");
        }
        getAddedOption().add(option);
    }
    public List<Option> getAddedOption() {
        if (addedOption == null) {
            addedOption = new ArrayList<>();
        }
        return addedOption;
    }
    public void transferAssets(double price) {
        this.moneyBalance -= price;
    }
}