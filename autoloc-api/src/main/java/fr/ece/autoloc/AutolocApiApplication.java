package fr.ece.autoloc;

import fr.ece.autoloc.domain.Agence;
import fr.ece.autoloc.domain.CategorieVehicule;
import fr.ece.autoloc.domain.Equipement;
import fr.ece.autoloc.domain.StatutVehicule;
import fr.ece.autoloc.domain.Vehicule;
import fr.ece.autoloc.repository.AgenceRepository;
import fr.ece.autoloc.repository.EquipementRepository;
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
	CommandLineRunner initDemoVehicles(
			AgenceRepository agenceRepository,
			EquipementRepository equipementRepository,
			VehiculeRepository vehiculeRepository
	) {
		return args -> {
			if (vehiculeRepository.count() > 0) {
				return;
			}
			Agence parisAgence = agenceRepository.save(
					new Agence("AutoLoc Paris Centre", "Paris", "10 Rue de Rivoli", "0140000001")
			);
			Equipement gps = equipementRepository.save(new Equipement("GPS"));
			Equipement clim = equipementRepository.save(new Equipement("Climatisation"));

			Vehicule clio = new Vehicule("AB-123-CD", "Renault", "Clio", CategorieVehicule.CITADINE, new BigDecimal("35.00"), StatutVehicule.DISPONIBLE);
			clio.setAgence(parisAgence);
			clio.addEquipement(clim);

			Vehicule peugeot = new Vehicule("EF-456-GH", "Peugeot", "3008", CategorieVehicule.SUV, new BigDecimal("65.00"), StatutVehicule.DISPONIBLE);
			peugeot.setAgence(parisAgence);
			peugeot.addEquipement(gps);
			peugeot.addEquipement(clim);

			Vehicule bmw = new Vehicule("IJ-789-KL", "BMW", "Serie 3", CategorieVehicule.BERLINE, new BigDecimal("85.00"), StatutVehicule.MAINTENANCE);
			bmw.setAgence(parisAgence);
			bmw.addEquipement(gps);

			List<Vehicule> demoVehicles = List.of(clio, peugeot, bmw);
			vehiculeRepository.saveAll(demoVehicles);
			log.info("Inserted {} demo vehicles for dev profile", demoVehicles.size());
		};
	}
}
