package fr.ece.autoloc.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@ConfigurationProperties(prefix = "autoloc.security")
public class SecurityProperties {

    private String managerUsername = "manager";
    private String managerPassword = "";
    private String agentUsername = "agent";
    private String agentPassword = "";
    private String userUsername = "student";
    private String userPassword = "";
    private String adminUsername = "admin";
    private String adminPassword = "";
    private Cors cors = new Cors();

    @Getter
    @Setter
    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>();
    }
}
