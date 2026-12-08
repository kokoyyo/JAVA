package repository;

import airlineSystem.AirlineSystem;
import exception.DepatureDateExpiredException;
import exception.DuplicatePassengerException;
import exception.FlightTicketNotFoundException;
import exception.InvalidFlightTicketException;
import model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import service.imple.EmailNotification;
import service.imple.SmsNotification;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/*
* В тестах используйте режим базы данных в памяти jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1,
*  чтобы тесты работали максимально быстро и не засоряли рабочую файловую базу.
Проверьте полный цикл Save & Load: сохраните UserSubscription с двумя опциями и
*  промокодом, затем прочитайте её по email из БД и проверьте через assertEquals,
*  что итоговая цена calculateBillingPrice() полностью совпала с исходной.

*/
public class FlightTicketRepositoryTest {
    private static final String TEST_JDBC_URL = "jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1";
    private FlightTicketRepository repository;
    private AirlineSystem airlineSystem;
    private AirlineSystem airlineSystem2;
    LocalDate date = LocalDate.now().plusDays(60);
    @BeforeEach
    void setUp() throws Exception{
        repository = new FlightTicketRepository(TEST_JDBC_URL, "sa", "");
        repository.initDatabase();
        try (Connection conn = DriverManager.getConnection(TEST_JDBC_URL, "sa", "");
             Statement stmt = conn.createStatement()) {
            stmt.execute("DELETE FROM FlightTicket_Options");
            stmt.execute("DELETE FROM FlightTickets");
        }
        airlineSystem = new AirlineSystem(new EmailNotification(), repository);
        airlineSystem2 = new AirlineSystem(new SmsNotification(), repository);
    }
    @Test
    @DisplayName("1. Полный цикл Save & Load: сохранение User с багажом и опциями")
    void shouldSaveAndLoadUserFlightTicketWithBaggageAndOptions(){
        String email = "kiseleva@mail.ru";

        Baggage baggage = Baggage.builder()
                .name("Базовый багаж")
                .weight(15)
                .build();
        User userTicket = User.builder()
                .passengerName("Киселева Ксения")
                .rate("BUSINESS")
                .priceOfTicket(23700)
                .departureDate(date)
                .phone("+74028903256")
                .moneyBalance(10000000)
                .includedBaggage(baggage)
                .build();
            userTicket.addOption(new Option("БАГАЖ", 5000, 24));
            userTicket.addOption(new Option("РУЧНАЯ КЛАДЬ", 1000, 8));
            double expectedPrice = userTicket.calculateFinalPrice();

            airlineSystem.registerFlightTicket(email, userTicket);
            FlightTicket loadedTicket = repository.findByEmail(email);

            assertNotNull(loadedTicket, "Подписка должна быть найдена в БД");
            assertInstanceOf(User.class, loadedTicket, "Тип восстановленного объекта должен быть User");
            assertEquals("Киселева Ксения", loadedTicket.getPassengerName());
            assertEquals(2, loadedTicket.getAddedOption().size(), "Должны загрузиться обе опции из второй таблицы");
            assertNotNull(loadedTicket.getAddedOption(), "Список опций должен восстановиться");
            assertEquals(expectedPrice, loadedTicket.calculateFinalPrice(), 0.01, "Расчетная цена после загрузки из БД должна совпадать с исходной");
    }
    @Test
    @DisplayName("2. Проверка того, что система выбрасывает исключение InvalidFlightTicketException при попытке создать билет с отрицательной ценой")
    void shouldThrowExceptionIfPriceIsNegative(){
        double negativePrice = -100000;
        assertThrows(InvalidFlightTicketException.class, () -> {
            new User("Александра Сычева", "+79032453423",negativePrice, "ECONOMY", date, 50000);
        }, "Создание билета с отрциательной стоимостью должно выбрасывать исключение InvalidFlightTicketException");
    }
    @Test
    @DisplayName("3. Расчет стоимости Corporate: тариф * лицензии, без багажа")
    void testCalculatePriceForCorporate() throws DepatureDateExpiredException {
        LocalDate date = LocalDate.now().plusDays(10);
        Corporate corporate = new Corporate("ООО Ромашка", "+79991234567", 10000, "BUSINESS", date, 500000, 3);

        double expected = 90000.0;
        assertEquals(expected, corporate.calculateFinalPrice(), 0.01);
    }

    @Test
    @DisplayName("4. Исключение: попытка оплаты несуществующего email")
    void shouldThrowExceptionWhenEmailNotFound(){
        String nonExistentEmail = "lalala@ray.ru";
        assertThrows(FlightTicketNotFoundException.class, ()->{
            airlineSystem.processPaymentByEmail(nonExistentEmail);
        }, "Оплата по отсутствующему в базе email дожна выбрасывать исключение FlightTicketNotFoundException");
    }
    @Test
    @DisplayName("5. Stream API: фильтрация vip-пассажиров выше заданного порога")
    void shouldFindOnlyBusinessPassengersAboveThreshold() throws DepatureDateExpiredException, DuplicatePassengerException {
        FlightTicket passenger1 = new User("VIP-пассажир1","+79082453467",4000.0,"ECONOMY", date, 30000);
        FlightTicket passenger2 = new User("VIP-пассажир","+75682453467",40000.0,"BUSINESS", date, 50000000);
        FlightTicket corporatePassenger = new Corporate("ООО Пятерочка", "+79082453423",555, "ECONOMY", date, 5555, 2);
        airlineSystem.registerFlightTicket("passenger1@test.com", passenger1);
        airlineSystem.registerFlightTicket("passenger2@test.com", passenger2);
        airlineSystem.registerFlightTicket("corporatePassenger@test.com", corporatePassenger);
        List<FlightTicket> vipPassengers = airlineSystem.findVIPTickets(3000);
        assertEquals(2, vipPassengers.size(), "В списке должно быть ровно 2 VIP-пассажира");
        assertFalse(vipPassengers.stream().anyMatch(t -> t.getPassengerName().equals("ООО Пятерочка")),
                "ООО Пятерочка с чеком 1110 руб. не должен попасть в VIP");
        assertTrue(vipPassengers.stream().anyMatch(t -> t.getPassengerName().equals("VIP-пассажир")),
                "VIP-клиент должен быть в списке");
    }

    @Test
    @DisplayName("6. Stream API: подсчет общей прогнозируемой выручки")
    void shouldCalculateTotalRevenueCorrectly() throws DepatureDateExpiredException, DuplicatePassengerException{
        FlightTicket passenger1 = new User("Пассажир 1","+79502341122",5000.0,"ECONOMY", date, 30000);
        FlightTicket passenger2 = new User("Пассажир 2","+79023412332",35000.0,"BUSINESS", date, 50000000);
        passenger2.addOption(new Option("РУЧНАЯ КЛАДЬ", 1000, 8));
        airlineSystem.registerFlightTicket("p1@mail.ru", passenger1);
        airlineSystem.registerFlightTicket("p2@mail.ru", passenger2);
        double totalRevenue = airlineSystem.calculateTotalRevenue();
        assertEquals(111000.0, totalRevenue,"Общая выручка должна учитывать тарифные коэффициенты и опции");
    }

    @Test
    @DisplayName("7. Проверка гранчиеного случая: багаж ровно 23 кг не требует доплаты")
    void shouldNotChargeExtraForExactLimitBaggage() throws Exception {
        Baggage exactly20Kg = Baggage.builder()
                .name("Базовый багаж")
                .weight(23.0)
                .build();
        double extraPrice = exactly20Kg.calculateExtraPrice();
        assertEquals(0.0, extraPrice, "За багаж весом ровно 23 кг доплаты быть не должно");
    }
}
