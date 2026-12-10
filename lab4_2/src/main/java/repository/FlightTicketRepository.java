package repository;

import exception.DataAccessException;
import exception.DepatureDateExpiredException;
import model.*;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class FlightTicketRepository {
    private final String url;
    private final String user;
    private final String passwd;

    public FlightTicketRepository(String url, String user, String passwd) {
        this.url = url;
        this.user = user;
        this.passwd = passwd;
    }

    private Connection getConnection() throws SQLException{
        return DriverManager.getConnection(url, user, passwd);
    }

    public void initDatabase(){
        try (InputStream is = getClass().getClassLoader().getResourceAsStream("schema.sql")) {
            if (is == null) {
                throw new DataAccessException("Файл schema.sql не найден в папке resources");
            }
            String sqlScript = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))
                    .lines()
                    .collect(Collectors.joining("\n"));
            try (Connection conn = getConnection();
                 Statement stmt = conn.createStatement()) {
                for (String query : sqlScript.split(";")) {
                    if (!query.isBlank()) {
                        stmt.execute(query.trim());
                    }
                }
            }
        } catch (Exception e) {
            throw new DataAccessException("Ошибка при инициализации базы данных", e);
        }
    }

    public void save(String email, FlightTicket ticket){
        String sql = """ 
                MERGE INTO FlightTickets (email, phone, passengerName, rate, ticket_type, priceOfTicket, licenses_count,
                departureDate, money_balance, included_baggage_name, included_baggage_weight, is_paid)
                KEY (email) 
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?)
                """;
        String deleteOptionsSql = "DELETE FROM FlightTicket_Options WHERE (flight_ticket_email = ?)";
        String insertOptionsSql = """
                INSERT INTO FlightTicket_Options (flight_ticket_email, option_name, option_price, option_weight)
                VALUES(?,?,?,?)
                """;

        try (Connection conn = getConnection()){
         conn.setAutoCommit(false);
         try (PreparedStatement ticketStmt = conn.prepareStatement(sql);
                PreparedStatement delOptStmt = conn.prepareStatement(deleteOptionsSql);
                PreparedStatement insOptStmt = conn.prepareStatement(insertOptionsSql)){
                boolean isCorporate = ticket instanceof Corporate;
                int licenses = isCorporate ? ((Corporate) ticket).getActiveLicensesCount() : 1;
                ticketStmt.setString(1, email);
                ticketStmt.setString(2, ticket.getPhone());
                ticketStmt.setString(3, ticket.getPassengerName());
                ticketStmt.setString(4, ticket.getRate());
                ticketStmt.setString(5, isCorporate ? "CORPORATE" : "USER");
                ticketStmt.setDouble(6, ticket.getPriceOfTicket());
                ticketStmt.setInt(7, licenses);
                ticketStmt.setDate(8, java.sql.Date.valueOf(ticket.getDepartureDate()));
                ticketStmt.setDouble(9, ticket.getMoneyBalance());
                if (ticket.getIncludedBaggage() != null) {
                    ticketStmt.setString(10, ticket.getIncludedBaggage().getName());
                    ticketStmt.setDouble(11, ticket.getIncludedBaggage().getWeight());
                } else {
                    ticketStmt.setString(10, null);
                    ticketStmt.setDouble(11, 0.0);
                }
                ticketStmt.setBoolean(12, ticket.isPaid());
                ticketStmt.executeUpdate();
                delOptStmt.setString(1, email);
                delOptStmt.executeUpdate();
                for (Option opt : ticket.getAddedOption()){
                    insOptStmt.setString(1, email);
                    insOptStmt.setString(2, opt.getName());
                    insOptStmt.setDouble(3, opt.getPrice());
                    insOptStmt.setDouble(4, opt.getWeight());
                    insOptStmt.addBatch();
                }
                insOptStmt.executeBatch();
                conn.commit();
                System.out.println("Билет и опции сохранена [" + email + "]");
         } catch (SQLException e){
             conn.rollback();
             throw new DataAccessException("Ошибка при сохранении билета", e);
         }
        }catch (SQLException e){
            throw  new DataAccessException("Ошибка подключения к БД", e);
        }
    }

    public FlightTicket findByEmail(String email){
        String selectTicketSql = "SELECT * FROM FlightTickets WHERE email = ?";
        try (Connection conn = getConnection(); PreparedStatement stmt = conn.prepareStatement(selectTicketSql)){
            stmt.setString(1, email);
            try (ResultSet rs = stmt.executeQuery()){
                if (rs.next()){
                    return mapRowToFlightTicket(conn, rs);
                }
                return null;
            }
        } catch (SQLException e){
            throw new DataAccessException("Ошибка при поиске билета по email:" + email, e);
        }
    }
    public List<FlightTicket> findAll(){
        String selectAllSql = "SELECT * FROM FlightTickets";
        List<FlightTicket> result = new ArrayList<>();
        try (Connection conn = getConnection(); PreparedStatement stmt = conn.prepareStatement(selectAllSql);ResultSet rs = stmt.executeQuery()){
            while (rs.next()){
                result.add(mapRowToFlightTicket(conn, rs));
            }
            return result;
        }catch (SQLException e){
            throw new DataAccessException("Ошибка при получении всех билетов из БД", e);
        }
    }

    private FlightTicket mapRowToFlightTicket(Connection conn, ResultSet rs) throws SQLException {
        String email = rs.getString("email");
        String phone = rs.getString("phone");
        String passengerName = rs.getString("passengerName");
        String rate = rs.getString("rate");
        String ticket_type = rs.getString("ticket_type");
        double priceOfTicket = rs.getDouble("priceOfTicket");
        int licenses_count = rs.getInt("licenses_count");
        Date departureDate = rs.getDate("departureDate");
        double balance = rs.getDouble("money_balance");
        String included_baggage_name = rs.getString("included_baggage_name");
        double included_baggage_weight = rs.getDouble("included_baggage_weight");
        boolean isPaid = rs.getBoolean("is_paid");
        Baggage baggage = new Baggage(included_baggage_name, included_baggage_weight);
        FlightTicket ticket;
        try {
            if ("CORPORATE".equalsIgnoreCase(ticket_type)) {
                ticket = new Corporate(email, passengerName, phone, priceOfTicket, rate,
                        departureDate.toLocalDate(), balance, licenses_count, null, isPaid);
            } else {
                ticket = new User(email, passengerName, phone, priceOfTicket, rate,
                        departureDate.toLocalDate(), balance, baggage, isPaid);
            }
        }   catch (DepatureDateExpiredException e) {
                throw new DataAccessException("Неверная дата вылета в БД для email " + email, e);
        }

        String selectOptionsSql = "SELECT option_name, option_price, option_weight FROM FlightTicket_Options WHERE flight_ticket_email = ?";
        try (PreparedStatement optStmt = conn.prepareStatement(selectOptionsSql)) {
            optStmt.setString(1, email);
            try (ResultSet optRs = optStmt.executeQuery()) {
                while (optRs.next()) {
                    ticket.addOption(new Option(
                            optRs.getString("option_name"),
                            optRs.getDouble("option_price"),
                            optRs.getDouble("option_weight"),
                            true
                    ));
                }
            }
        }
        return ticket;
    }
    public List<String> findAllEmails() {
        List<String> emails = new ArrayList<>();
        String sql = "SELECT email FROM FlightTickets";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                emails.add(rs.getString("email"));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при получении email", e);
        }
        return emails;
    }
    public FlightTicket findByPhone(String phone){
        String selectTicketSql = "SELECT * FROM FlightTickets WHERE phone = ?";
        try (Connection conn = getConnection(); PreparedStatement stmt = conn.prepareStatement(selectTicketSql)){
            stmt.setString(1, phone);
            try (ResultSet rs = stmt.executeQuery()){
                if (rs.next()){
                    return mapRowToFlightTicket(conn, rs);
                }
                return null;
            }
        } catch (SQLException e){
            throw new DataAccessException("Ошибка при поиске билета по телефону: " + phone, e);
        }
    }
}
