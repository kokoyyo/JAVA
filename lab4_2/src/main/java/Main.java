import lombok.extern.slf4j.Slf4j;
import model.*;
import repository.FlightTicketRepository;
import service.NotificationService;
import airlineSystem.AirlineSystem;
import exception.*;
import service.ConsoleNotificationService;
import net.datafaker.Faker;
import service.imple.EmailNotification;
import service.imple.SmsNotification;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Slf4j
public class Main {
    private static final String JDBC_URL = "jdbc:h2:./data/airlinesystem_db";
    private static final String DB_USER = "sa";
    private static final String DB_PASSWORD = "";

    private static void generatePassangers(AirlineSystem airlineSystem, int count){
        Faker faker = new Faker(new Locale("ru"));
        Faker englishfaker = new Faker(new Locale("en"));
        String[] rates = {"ECONOMY", "COMFORT", "BUSINESS"};
        String[] availableOptions = {"БАГАЖ", "РУЧНАЯ КЛАДЬ"};
        for (int i=0;i<count;i++){
            String name =faker.name().fullName();
            double priceTicket = faker.number().randomDouble(2, 2000, 200000);
            String rate = rates[faker.random().nextInt(rates.length)];
            String email = i + "_" + englishfaker.internet().emailAddress();
            String phone = "+79" + faker.number().digits(9);
            double balance = faker.number().randomDouble(2, 50, 2000000);
            LocalDate departureDate = LocalDate.now().plusDays(1 + faker.random().nextInt(30));
            FlightTicket ticket;
            if (i % 10 == 0) {
                ticket = Corporate.builder()
                        .passengerName(faker.company().name())
                        .phone(phone)
                        .priceOfTicket(priceTicket)
                        .rate(rate)
                        .departureDate(departureDate)
                        .moneyBalance(balance)
                        .activeLicensesCount(faker.number().numberBetween(2, 10))
                        .build();
            } else {
                double baggageWeight = faker.number().randomDouble(2, 0, 40);
                Baggage userBaggage = Baggage.builder()
                        .name("Базовый багаж")
                        .weight(baggageWeight)
                        .build();
                ticket = User.builder()
                        .passengerName(name)
                        .phone(phone)
                        .priceOfTicket(priceTicket)
                        .rate(rate)
                        .departureDate(departureDate)
                        .moneyBalance(balance)
                        .includedBaggage(userBaggage)
                        .build();
                int countOfOptions = faker.number().numberBetween(1, 4);
                for (int j = 0; j < countOfOptions; j++) {
                    String optionName = availableOptions[faker.random().nextInt(availableOptions.length)];
                    double optionPrice = faker.number().numberBetween(0, 2500);
                    ticket.addOption(Option.builder()
                            .name(optionName)
                            .price(optionPrice)
                            .weight(faker.random().nextDouble(0, 32))
                            .build());
                }
                if (faker.bool().bool()) {
                    ticket.addOption(Option.builder()
                            .name("РУЧНАЯ КЛАДЬ")
                            .price(0)
                            .weight(faker.number().randomDouble(2, 5, 10))
                            .build());
                }
            }
            airlineSystem.registerFlightTicket(email, ticket);
        }
    }
    public static void main(String[] args) throws FlightTicketNotFoundException, InsufficientFundsException {

        FlightTicketRepository repository = new FlightTicketRepository(JDBC_URL, DB_USER, DB_PASSWORD);
        repository.initDatabase();
        NotificationService emailService = new EmailNotification();
        NotificationService smsService = new SmsNotification();
        AirlineSystem system = new AirlineSystem(emailService, repository);

//        if (system.getTotalFlightTickets() == 0){
//            generatePassangers(system, 30);
//        }else {
//            System.out.println("[Система] Данные успешно загружены из существующего файла БД H2");
//        }
        System.out.println("\n=== ПОЛНЫЙ СПИСОК ПОДПИСОК В БД H2 ===");
        repository.findAll().forEach(System.out::println);
        System.out.println("\n=========ОТПРАВКА SMS-УВЕДОМЛЕНИЙ ПЕРВЫМ 10 ПАССАЖИРАМ=========");
        List<FlightTicket> allTickets = repository.findAll();
        allTickets.stream().limit(10).forEach(ticket -> {
            String msg = "Уважаемый " + ticket.getPassengerName() + ", ваш билет оформлен!";
            smsService.sendNotification(msg, ticket.getPhone());
        });
        System.out.println("\n=========ОТПРАВКА EMAIL-УВЕДОМЛЕНИЙ ПЕРВЫМ 10 ПАССАЖИРАМ=========");
        List<String> emails = repository.findAllEmails();
        emails.stream().limit(10).forEach(email -> {
            try {
                system.processPaymentByEmail(email);
            } catch (FlightTicketNotFoundException | InsufficientFundsException e) {
                System.out.println("[Ошибка для " + email + "]: " + e.getMessage());
            }
        });


        System.out.println("--------------АНАЛИТИКА STREAM API--------------");
        System.out.println("\nВсего записей в базе: " + system.getTotalFlightTickets());
        System.out.println("\nОбщая выручка: " + system.calculateTotalRevenue());
        System.out.println("\nКоличество BUSINESS билетов: " + system.countBusinessTickets());
        List<FlightTicket> businessClients = system.findVIPTickets(30000);
        System.out.println("\nVIP-пассажиры (стоимость билета > 30000 руб.): " + businessClients.size());
        businessClients.stream().limit(5).forEach(ticket -> System.out.printf("  * %s [%s] — %.2f руб. (опций: %d)%n",
                ticket.getPassengerName(), ticket.getRate(), ticket.calculateFinalPrice(), ticket.getAddedOption().size()));
        System.out.println("\nРаспределение по тарифам:");
        Map<String, List<FlightTicket>> grouped = system.groupTicketsByRate();
        grouped.forEach((plan, tickets) -> System.out.printf("  - Тариф %s: %d чел.%n", plan, tickets.size()));
        System.out.println("=========Проверка обработки исключений=========");
        try{
            system.processPaymentByEmail("some_email@mail.ru");
        }catch(FlightTicketNotFoundException | InsufficientFundsException e) {
            System.out.println("[Перехвачено исключение] " + e.getMessage());
        }


    }
}
