package fr.ece.autoloc;

import fr.ece.autoloc.domain.CategorieVehicule;
import fr.ece.autoloc.domain.StatutVehicule;
import fr.ece.autoloc.domain.Vehicule;
import fr.ece.autoloc.repository.VehiculeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;

import java.math.BigDecimal;
import java.util.List;

@SpringBootApplication
public class AutolocApiApplication {

	private static final Logger log = LoggerFactory.getLogger(AutolocApiApplication.class);

	public static void main(String[] args) {
		SpringApplication.run(AutolocApiApplication.class, args);
	}

	@Bean
	@Profile("dev")
	CommandLineRunner initDemoVehicles(VehiculeRepository vehiculeRepository) {
		return args -> {
			if (vehiculeRepository.count() > 0) {
				return;
			}
			List<Vehicule> demoVehicles = List.of(
					new Vehicule(null, "AB-123-CD", "Renault", "Clio", CategorieVehicule.CITADINE, new BigDecimal("35.00"), StatutVehicule.DISPONIBLE),
					new Vehicule(null, "EF-456-GH", "Peugeot", "3008", CategorieVehicule.SUV, new BigDecimal("65.00"), StatutVehicule.DISPONIBLE),
					new Vehicule(null, "IJ-789-KL", "BMW", "Serie 3", CategorieVehicule.BERLINE, new BigDecimal("85.00"), StatutVehicule.MAINTENANCE)
			);
			vehiculeRepository.saveAll(demoVehicles);
			log.info("Inserted {} demo vehicles for dev profile", demoVehicles.size());
		};
	}
}
