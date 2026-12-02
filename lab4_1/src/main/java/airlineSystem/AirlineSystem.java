package airlineSystem;
import exception.DuplicatePassengerException;
import exception.FlightTicketNotFoundException;
import exception.InsufficientFundsException;
import exception.InvalidEmailException;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import model.FlightTicket;
import model.Option;
import repository.FlightTicketRepository;
import service.NotificationService;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@RequiredArgsConstructor
public class AirlineSystem {
    private final NotificationService notificationService;
    private final FlightTicketRepository repository;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,6}$");
    public void registerFlightTicket(String email, FlightTicket ticket){
        if (email == null || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new InvalidEmailException("Неверный email. [Передано: " + email + "]");
        }
        repository.save(email, ticket);
    }

    public List<FlightTicket> findVIPTickets(double minCost){
        return repository.findAll().stream().filter(ticket -> ticket.calculateFinalPrice() > minCost).toList();
    }
    public long countBusinessTickets(){
        return repository.findAll().stream().filter( ticket -> ticket.getRate().equals("BUSINESS")).count();

    }
    public Map<String, Long> getTicketCountByRate(){
        return repository.findAll().stream().collect(Collectors.groupingBy(FlightTicket::getRate, Collectors.counting()));
    }
    public Map<String, List<FlightTicket>> groupTicketsByRate() {
        return repository.findAll().stream().collect(Collectors.groupingBy(FlightTicket::getRate));
    }
    public double calculateTotalRevenue(){
        double total = repository.findAll().stream().mapToDouble(FlightTicket::calculateFinalPrice).sum();
        return Math.round(total*100.0)/100.0;
    }
    public void processPaymentByEmail(String email) throws FlightTicketNotFoundException, InsufficientFundsException{
        FlightTicket ticket= repository.findByEmail(email);
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        if (ticket == null){
            throw new FlightTicketNotFoundException("Билет с email " + email + " не был оформлен в системе.");
        }
        double finalPrice = ticket.calculateFinalPrice();
        if (ticket.getMoneyBalance() < finalPrice){
            throw new InsufficientFundsException("На балансе недостаточно средств. [К оплате: " + finalPrice + " рублей. Баланс " + ticket.getMoneyBalance() + " руб.]");
        }
        String message = String.format("%tF, %tT: Билет оплачен на имя %s.\n Тариф [%s]. К оплате: %.2f руб.", now, now,ticket.getPassengerName(),ticket.getRate(), finalPrice);
        notificationService.sendNotification(message,email);
    }
    public int getTotalFlightTickets(){
        return repository.findAll().size();
    }
//    public void printDatabase() {
//        System.out.println("\n================ БАЗА ДАННЫХ ПАССАЖИРОВ ================");
//        System.out.printf("%-30s | %-25s | %-10s | %-10s%n", "Email", "Имя пассажира", "Тариф", "Цена");
//        System.out.println("--------------------------------------------------------------------------");
//
//        for (Map.Entry<String, FlightTicket> entry : database.entrySet()) {
//            String email = entry.getKey();
//            FlightTicket ticket = entry.getValue();
//
//            System.out.printf("%-30s | %-25s | %-10s | %-10.2f%n",
//                    email,
//                    ticket.getPassengerName(),
//                    ticket.getRate(),
//                    ticket.calculateFinalPrice());
//        }
//        System.out.println("==========================================================");
//        System.out.println("Всего записей: " + database.size());
//    }

}
