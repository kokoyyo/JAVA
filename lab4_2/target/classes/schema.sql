CREATE TABLE IF NOT EXISTS FlightTickets(
    email VARCHAR(255) PRIMARY KEY,
    phone VARCHAR(12) NOT NULL UNIQUE,
    passengerName VARCHAR(255) NOT NULL,
    rate VARCHAR(10) NOT NULL,
    ticket_type VARCHAR(20) NOT NULL,
    priceOfTicket DOUBLE NOT NULL,
    licenses_count INT DEFAULT 1,
    departureDate DATE,
    money_balance DOUBLE DEFAULT 0.0,
    included_baggage_name VARCHAR(100),
    included_baggage_weight DOUBLE,
    is_paid BOOLEAN DEFAULT FALSE
);

CREATE TABLE IF NOT EXISTS FlightTicket_Options(
    id INT AUTO_INCREMENT PRIMARY KEY,
    flight_ticket_email VARCHAR(255) NOT NULL,
    option_name VARCHAR(100) NOT NULL,
    option_price DOUBLE NOT NULL,
    option_weight DOUBLE NOT NULL,
    FOREIGN KEY (flight_ticket_email) REFERENCES FlightTickets(email) ON DELETE CASCADE
);