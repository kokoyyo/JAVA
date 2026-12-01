package model;

import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

@Getter
@ToString
@Builder
public class Baggage {
    private final String name;
    private final double weight;
    public Baggage(String name, double weight) {
        this.name = (name != null) ? name.toUpperCase() : "БАГАЖ";
        this.weight = weight;
    }
    public double calculateExtraPrice() {
        if (weight > 23.0) {
            double extraKg = weight - 23.0;
            return extraKg * 500.0;
        }
        return 0.0;
    }
}