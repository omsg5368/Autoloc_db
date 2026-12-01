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
import org.springframework.transaction.support.TransactionTemplate;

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
			TransactionTemplate transactionTemplate,
			AgenceRepository agenceRepository,
			EquipementRepository equipementRepository,
			VehiculeRepository vehiculeRepository
	) {
		return args -> transactionTemplate.executeWithoutResult(status ->
				seedDemoData(agenceRepository, equipementRepository, vehiculeRepository)
		);
	}

	private void seedDemoData(
			AgenceRepository agenceRepository,
			EquipementRepository equipementRepository,
			VehiculeRepository vehiculeRepository
	) {
		Agence parisAgence = agenceRepository.findAll().stream().findFirst().orElseGet(() ->
				agenceRepository.save(new Agence("AutoLoc Paris Centre", "Paris", "10 Rue de Rivoli", "0140000001"))
		);

		if (equipementRepository.count() == 0) {
			equipementRepository.save(new Equipement("GPS"));
			equipementRepository.save(new Equipement("Climatisation"));
		}

		List<Equipement> equipements = equipementRepository.findAll();
		if (vehiculeRepository.count() == 0) {
			Vehicule clio = new Vehicule("AB-123-CD", "Renault", "Clio", CategorieVehicule.CITADINE, new BigDecimal("35.00"), StatutVehicule.DISPONIBLE);
			Vehicule peugeot = new Vehicule("EF-456-GH", "Peugeot", "3008", CategorieVehicule.SUV, new BigDecimal("65.00"), StatutVehicule.DISPONIBLE);
			Vehicule bmw = new Vehicule("IJ-789-KL", "BMW", "Serie 3", CategorieVehicule.BERLINE, new BigDecimal("85.00"), StatutVehicule.MAINTENANCE);

			List<Vehicule> demoVehicles = List.of(clio, peugeot, bmw);
			for (Vehicule v : demoVehicles) {
				v.setAgence(parisAgence);
				equipements.forEach(v::addEquipement);
			}
			vehiculeRepository.saveAll(demoVehicles);
			log.info("Inserted {} demo vehicles linked to agency '{}'", demoVehicles.size(), parisAgence.getNom());
			return;
		}

		List<Vehicule> unlinked = vehiculeRepository.findAll().stream()
				.filter(v -> v.getAgence() == null)
				.toList();
		if (!unlinked.isEmpty()) {
			for (Vehicule v : unlinked) {
				v.setAgence(parisAgence);
				if (v.getEquipements().isEmpty()) {
					equipements.forEach(v::addEquipement);
				}
			}
			vehiculeRepository.saveAll(unlinked);
			log.info("Linked {} existing demo vehicles to agency '{}'", unlinked.size(), parisAgence.getNom());
		}
	}
}
