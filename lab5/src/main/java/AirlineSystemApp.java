import  airlineSystem.AirlineSystem;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import repository.FlightTicketRepository;
import service.imple.EmailNotification;
import ui.MainController;
/*
*при старте инициализирует подключение к БД H2 (SubscriptionRepository),
* создает сервис Billing и открывает главное окно программы.
*/
public class AirlineSystemApp extends Application{
    private static final String JDBC_URL = "jdbc:h2:./data/skyservice_db";
    private static final String DB_USER = "sa";
    private static final String DB_PASSWORD = "";
    private AirlineSystem airlineSystem;
    @Override
    public void init(){
        FlightTicketRepository repository = new FlightTicketRepository(JDBC_URL, DB_USER, DB_PASSWORD);
        repository.initDatabase();
        this.airlineSystem=new AirlineSystem(new EmailNotification(), repository);
    }
    public void start(Stage primaryStage) throws Exception{
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/view/main_view.fxml"));
        Parent root = loader.load();
        MainController controller = loader.getController();
        controller.setAirlineSystem(airlineSystem);
        primaryStage.setTitle("AirlineSystem - Покупка Авиабилетов");
        primaryStage.setScene(new Scene(root));
        primaryStage.setMinWidth(800);
        primaryStage.setMinHeight(600);
        primaryStage.show();
    }
    public static void main(String[] args){
        launch(args);
    }
}
