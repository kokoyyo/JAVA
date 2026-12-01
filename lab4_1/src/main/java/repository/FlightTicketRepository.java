package repository;

import exception.DataAccessException;
import model.Corporate;
import model.FlightTicket;
import model.Option;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.*;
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
    /**
     * Читает schema.sql из resources и создает таблицы при старте.
     */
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
                departureDate, included_baggage_name, included_baggage_weight)
                KEY (email) 
                VALUES (?,?,?,?,?,?,?,?,?,?)
                """;
        String deleteOptionsSql = "DELETE FROM FlightTicket_Options WHERE (flight_ticket_email = ?)";
        String insertOptionsSql = """
                INSERT INTO FlightTicket_Options (flight_ticket_email, flight_ticket_phone, option_name, option_price, option_weight)
                VALUES(?,?,?,?,?)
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
                if (ticket.getIncludedBaggage() != null) {
                    ticketStmt.setString(9, ticket.getIncludedBaggage().getName());
                    ticketStmt.setDouble(10, ticket.getIncludedBaggage().getWeight());
                } else {
                    ticketStmt.setString(9, null);
                    ticketStmt.setDouble(10, 0.0);
                }
                ticketStmt.executeUpdate();
                delOptStmt.setString(1, email);
                delOptStmt.executeUpdate();
                for (Option opt : ticket.getAddedOption()){
                    insOptStmt.setString(1, email);
                    insOptStmt.setString(2, opt.getPhone());
                    insOptStmt.setString(3, opt.getName());
                    insOptStmt.setDouble(4, opt.getPrice());
                    insOptStmt.setDouble(5, opt.getWeight());
                    insOptStmt.executeUpdate();
                }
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
   // public List<FlightTicket> findByPhone(String phone){}
    public List<FlightTicket> findAll(){
        String selectAllSql = "SELECT * FROM FlightTickets";
        List<FlightTicket> result = new ArrayList<>();
        try (Connection conn = getConnection(); PreparedStatement stmt = conn.prepareStatement(selectAllSql);ResultSet rs = stmt.executeQuery()){
            while (rs.next()){
                result.add(mapToRawFlightTicket(conn, rs));
            }
            return result;
        }catch (SQLException e){
            throw new DataAccessException("Ошибка при получении всех билетов из БД", e);
        }
    }

}
