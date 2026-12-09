package model;
import exception.InvalidOptionException;
import exception.DepatureDateExpiredException;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import lombok.ToString;

import java.time.LocalDate;

@ToString(callSuper = true)
@SuperBuilder
public class Corporate extends FlightTicket{
    @Getter
    private final int activeLicensesCount;
    public Corporate(String email, String passengerName, String phone, double priceOfTicket, String rate, LocalDate date, double balance, int activeLicensesCount)
            throws DepatureDateExpiredException {
        super(email, passengerName, phone, priceOfTicket, rate.toUpperCase(), date, balance, true);
        this.activeLicensesCount = Math.max(1, activeLicensesCount);
    }

    public Corporate(String email, String passengerName, String phone, double priceOfTicket, String rate, LocalDate date, double balance, int activeLicensesCount, Baggage baggage, boolean isPaid)
            throws DepatureDateExpiredException {
        super(email, passengerName, phone, priceOfTicket, rate.toUpperCase(), date, balance, baggage, isPaid);
        this.activeLicensesCount = Math.max(1, activeLicensesCount);
    }
    @Override
    public void addOption(Option option){
        if (option.getWeight() >10.0){
            throw new InvalidOptionException("Корпоративные клиенты не могут провозить багаж.");
        }
        super.addOption(option);
    }
    public double calculateFinalPrice(){
        final double priceWithRate = switch (getRate().toUpperCase()){
            case "ECONOMY" -> 1.0;
            case "COMFORT" -> 1.5;
            case "BUSINESS" -> 3.0;
            default -> {
                System.out.println("[Система] Неизвестный тариф. Применен базовый коэффициент.");
                yield 1.0;
            }
        };
        double finalPriceOfTicket = getPriceOfTicket() * priceWithRate*activeLicensesCount;
        double priceOfOptions = 0.0;
        for (Option opt : getAddedOption()) {
            priceOfOptions += opt.getPrice();
        }

        finalPriceOfTicket += priceOfOptions;
        return Math.round(finalPriceOfTicket*100.0)/100.0;
    }
}
