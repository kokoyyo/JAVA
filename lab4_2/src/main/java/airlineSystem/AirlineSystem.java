package airlineSystem;
import exception.*;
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
    public void registerFlightTicket(String email, FlightTicket ticket) {
        if (email == null || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new InvalidEmailException("Неверный email. [Передано: " + email + "]");
        }
        if (repository.findByEmail(email) != null) {
            throw new DuplicatePassengerException("Пассажир с email " + email + " уже зарегистрирован.");
        }
        if (repository.findByPhone(ticket.getPhone()) != null) {
            throw new DuplicatePassengerException("Пассажир с телефоном " + ticket.getPhone() + " уже зарегистрирован.");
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
        if (ticket.isPaid()) {
            throw new TicketAlreadyPaidException("Билет с email " + email + " уже был оплачен ранее.");
        }
        double finalPrice = ticket.calculateFinalPrice();
        if (ticket.getMoneyBalance() < finalPrice){
            throw new InsufficientFundsException("На балансе недостаточно средств. [К оплате: " + finalPrice + " рублей. Баланс " + ticket.getMoneyBalance() + " руб.]");
        }
        ticket.transferAssets(finalPrice);
        ticket.setPaid(true);
        repository.save(email,ticket);
        String message = String.format("%tF, %tT: Билет оплачен на имя %s.\n Тариф [%s]. К оплате: %.2f руб.", now, now,ticket.getPassengerName(),ticket.getRate(), finalPrice);
        notificationService.sendNotification(message,email);
    }
    public int getTotalFlightTickets(){
        return repository.findAll().size();
    }
    public List<FlightTicket> getAllFlightTickets(){return repository.findAll();}
    public void processPaymentByPhone(String phone) throws FlightTicketNotFoundException, InsufficientFundsException {
        FlightTicket ticket = repository.findByPhone(phone);
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        if (ticket == null) {
            throw new FlightTicketNotFoundException("Билет с телефоном " + phone + " не был оформлен в системе.");
        }
        if (ticket.isPaid()) {
            throw new TicketAlreadyPaidException("Билет с телефоном " + phone + " уже был оплачен ранее.");
        }
        double finalPrice = ticket.calculateFinalPrice();
        if (ticket.getMoneyBalance() < finalPrice) {
            throw new InsufficientFundsException("На балансе недостаточно средств. [К оплате: " + finalPrice + " рублей. Баланс " + ticket.getMoneyBalance() + " руб.]");
        }
        ticket.transferAssets(finalPrice);
        ticket.setPaid(true);
        repository.save(ticket.getEmail(), ticket);
        String message = String.format("%tF, %tT: Билет оплачен на имя %s.\n Тариф [%s]. К оплате: %.2f руб.", now, now, ticket.getPassengerName(), ticket.getRate(), finalPrice);
        notificationService.sendNotification(message, phone);
    }
}
