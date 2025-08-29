// Spring Boot Application that generates a webhook, solves a SQL problem, and sends the solution.
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.LocalDate;
import java.time.Period;
import java.util.HashMap;
import java.util.Map;

// Main application class
@SpringBootApplication
public class Application {

    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}

// Component that runs on application startup
@Component
class WebhookProcessor implements CommandLineRunner {

    // User details for the initial POST request
    private static final String MY_NAME = "John Doe";
    private static final String MY_REG_NO = "REG12347";
    private static final String MY_EMAIL = "john@example.com";

    // API endpoints
    private static final String GENERATE_WEBHOOK_URL = "https://bfhldevapigw.healthrx.co.in/hiring/generateWebhook/JAVA";
    private static final String SUBMIT_SOLUTION_URL = "https://bfhldevapigw.healthrx.co.in/hiring/testWebhook/JAVA";

    @Override
    public void run(String... args) throws Exception {
        System.out.println("Starting Webhook Processing...");

        // Step 1: Generate Webhook
        Map<String, String> requestBody = new HashMap<>();
        requestBody.put("name", MY_NAME);
        requestBody.put("regNo", MY_REG_NO);
        requestBody.put("email", MY_EMAIL);

        System.out.println("Sending POST request to generate webhook...");
        WebClient client = WebClient.create();

        // This is a synchronous call for simplicity in this example
        Map<String, String> response = client.post()
                .uri(GENERATE_WEBHOOK_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .body(BodyInserters.fromValue(requestBody))
                .retrieve()
                .bodyToMono(Map.class)
                .block();

        if (response == null || !response.containsKey("accessToken") || !response.containsKey("webhook")) {
            System.err.println("Failed to get a valid response from webhook generation API.");
            return;
        }

        String accessToken = response.get("accessToken");
        String webhookUrl = response.get("webhook");

        System.out.println("Webhook URL: " + webhookUrl);
        System.out.println("Access Token received.");

        // Step 2 & 3: Solve the SQL problem from the provided PDF
        String finalQuery = solveSqlProblemFromPdf();

        if (finalQuery.isEmpty()) {
            System.err.println("Could not solve the SQL question.");
            return;
        }

        System.out.println("Final SQL Query: " + finalQuery);

        // Step 4: Submit the solution
        Map<String, String> solutionBody = new HashMap<>();
        solutionBody.put("finalQuery", finalQuery);

        System.out.println("Submitting solution to the webhook...");

        client.post()
                .uri(SUBMIT_SOLUTION_URL)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(BodyInserters.fromValue(solutionBody))
                .retrieve()
                .bodyToMono(String.class)
                .doOnSuccess(result -> System.out.println("Solution submitted successfully."))
                .doOnError(error -> System.err.println("Error submitting solution: " + error.getMessage()))
                .block();

    }

    /**
     * Solves the SQL problem described in the provided PDF.
     * The problem asks to find the highest salary credited on a day other than the 1st of the month,
     * and retrieve the employee's name, age, and department.
     * @return The final SQL query string.
     */
    private String solveSqlProblemFromPdf() {
        // The problem is to find the highest salary not on the 1st day of the month
        // and get the employee's name, age, and department.

        // The query needs to:
        // 1. Join EMPLOYEE, PAYMENTS, and DEPARTMENT tables.
        // 2. Filter out payments made on the 1st day of any month.
        // 3. Find the maximum amount from the filtered payments.
        // 4. Join back to the tables to get the details of the employee who received that salary.
        // 5. Use DATEDIFF or similar function to calculate age based on DOB and current date.
        // 6. Concatenate FIRST_NAME and LAST_NAME.

        String sqlQuery = "SELECT\n" +
                "    T3.AMOUNT AS SALARY,\n" +
                "    CONCAT(T2.FIRST_NAME, ' ', T2.LAST_NAME) AS NAME,\n" +
                "    YEAR(CURDATE()) - YEAR(T2.DOB) - (RIGHT(CURDATE(), 5) < RIGHT(T2.DOB, 5)) AS AGE,\n" +
                "    T1.DEPARTMENT_NAME AS DEPARTMENT_NAME\n" +
                "FROM\n" +
                "    DEPARTMENT AS T1\n" +
                "JOIN\n" +
                "    EMPLOYEE AS T2 ON T1.DEPARTMENT_ID = T2.DEPARTMENT\n" +
                "JOIN\n" +
                "    PAYMENTS AS T3 ON T2.EMP_ID = T3.EMP_ID\n" +
                "WHERE\n" +
                "    DAY(T3.PAYMENT_TIME) != 1\n" +
                "ORDER BY\n" +
                "    T3.AMOUNT DESC\n" +
                "LIMIT 1;";

        return sqlQuery;
    }
}
