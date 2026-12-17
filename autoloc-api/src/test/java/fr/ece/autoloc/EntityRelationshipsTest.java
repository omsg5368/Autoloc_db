package fr.ece.autoloc;

import fr.ece.autoloc.domain.*;
import fr.ece.autoloc.repository.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class EntityRelationshipsTest {

    @Autowired private AgenceRepository agenceRepository;
    @Autowired private EmployeRepository employeRepository;
    @Autowired private VehiculeRepository vehiculeRepository;
    @Autowired private EquipementRepository equipementRepository;
    @Autowired private ClientRepository clientRepository;
    @Autowired private ReservationRepository reservationRepository;
    @Autowired private ContratRepository contratRepository;
    @Autowired private PaiementRepository paiementRepository;
    @Autowired private EntityManager entityManager;

    @Test
    void persistsAndNavigatesCompleteAutoLocGraph() {
        Agence agence = agenceRepository.save(
                new Agence("AutoLoc Lyon", "Lyon", "25 Place Bellecour", "0478000001")
        );

        Employe agent = employeRepository.save(
                new Employe("Dupont", "Camille", RoleEmploye.AGENT, agence)
        );
        agence.addEmploye(agent);

        Equipement gps = equipementRepository.save(new Equipement("Test-GPS-Nav"));
        Equipement siegeBebe = equipementRepository.save(new Equipement("Test-Siege-Bebe"));

        Vehicule vehicule = new Vehicule(
                "ZZ-999-ZZ",
                "Peugeot",
                "208",
                CategorieVehicule.CITADINE,
                new BigDecimal("42.50"),
                StatutVehicule.DISPONIBLE
        );
        agence.addVehicule(vehicule);
        vehicule.addEquipement(gps);
        vehicule.addEquipement(siegeBebe);

        Maintenance maintenance = new Maintenance(
                LocalDate.now().minusDays(2),
                LocalDate.now().minusDays(1),
                "Revision des freins",
                vehicule
        );
        vehicule.addMaintenance(maintenance);
        vehicule = vehiculeRepository.save(vehicule);

        Client client = clientRepository.save(
                new Client(
                        "Martin",
                        "Lucas",
                        "lucas.martin.test@example.com",
                        "0611223344",
                        "PERMIS-TEST-001",
                        LocalDate.now()
                )
        );

        Reservation reservation = new Reservation(
                LocalDate.now().plusDays(1),
                LocalDate.now().plusDays(4),
                StatutReservation.CONFIRMEE,
                client,
                vehicule
        );
        reservation.setEmploye(agent);

        Contrat contrat = new Contrat(LocalDate.now(), new BigDecimal("127.50"), true, reservation);
        Paiement paiement = new Paiement(new BigDecimal("127.50"), LocalDateTime.now(), ModePaiement.CARTE, contrat);
        contrat.addPaiement(paiement);
        reservation.attachContrat(contrat);

        reservation = reservationRepository.save(reservation);

        entityManager.flush();
        entityManager.clear();

        Reservation reloaded = reservationRepository.findById(reservation.getIdReservation()).orElseThrow();
        assertThat(reloaded.getClient().getEmail()).isEqualTo("lucas.martin.test@example.com");
        assertThat(reloaded.getEmploye().getNom()).isEqualTo("Dupont");
        assertThat(reloaded.getVehicule().getAgence().getVille()).isEqualTo("Lyon");
        assertThat(reloaded.getVehicule().getEquipements()).hasSize(2);
        assertThat(reloaded.getVehicule().getMaintenances()).hasSize(1);
        assertThat(reloaded.getContrat()).isNotNull();
        assertThat(reloaded.getContrat().getPaiements()).hasSize(1);
        assertThat(reloaded.getContrat().getPaiements().get(0).getModePaiement()).isEqualTo(ModePaiement.CARTE);
    }

    @Test
    void clientPersistCascadesNewReservation() {
        Vehicule vehicule = vehiculeRepository.save(new Vehicule(
                "CC-111-DD",
                "Renault",
                "Megane",
                CategorieVehicule.BERLINE,
                new BigDecimal("55.00"),
                StatutVehicule.DISPONIBLE
        ));

        Client client = new Client(
                "Durand",
                "Claire",
                "claire.durand.test@example.com",
                "0622334455",
                "PERMIS-TEST-002",
                LocalDate.now()
        );
        Reservation reservation = new Reservation(
                LocalDate.now().plusDays(2),
                LocalDate.now().plusDays(5),
                StatutReservation.EN_ATTENTE,
                client,
                vehicule
        );
        client.addReservation(reservation);

        client = clientRepository.save(client);
        entityManager.flush();
        entityManager.clear();

        Client reloaded = clientRepository.findById(client.getIdClient()).orElseThrow();
        assertThat(reloaded.getReservations()).hasSize(1);
        assertThat(reloaded.getReservations().get(0).getStatut()).isEqualTo(StatutReservation.EN_ATTENTE);
    }

    @Test
    void contratOrphanRemovalDeletesDetachedPaiement() {
        Vehicule vehicule = vehiculeRepository.save(new Vehicule(
                "OR-222-PH",
                "Peugeot",
                "2008",
                CategorieVehicule.SUV,
                new BigDecimal("60.00"),
                StatutVehicule.DISPONIBLE
        ));
        Client client = clientRepository.save(new Client(
                "Bernard",
                "Paul",
                "paul.bernard.test@example.com",
                "0633445566",
                "PERMIS-TEST-003",
                LocalDate.now()
        ));
        Reservation reservation = new Reservation(
                LocalDate.now().plusDays(1),
                LocalDate.now().plusDays(3),
                StatutReservation.CONFIRMEE,
                client,
                vehicule
        );
        Contrat contrat = new Contrat(LocalDate.now(), new BigDecimal("120.00"), true, reservation);
        Paiement p1 = new Paiement(new BigDecimal("60.00"), LocalDateTime.now(), ModePaiement.CARTE, contrat);
        Paiement p2 = new Paiement(new BigDecimal("60.00"), LocalDateTime.now(), ModePaiement.VIREMENT, contrat);
        contrat.addPaiement(p1);
        contrat.addPaiement(p2);
        reservation.attachContrat(contrat);

        reservation = reservationRepository.save(reservation);
        entityManager.flush();

        Long contratId = reservation.getContrat().getIdContrat();
        Long removedPaiementId = reservation.getContrat().getPaiements().get(0).getIdPaiement();

        Contrat managedContrat = contratRepository.findById(contratId).orElseThrow();
        Paiement toRemove = managedContrat.getPaiements().get(0);
        managedContrat.removePaiement(toRemove);
        entityManager.flush();
        entityManager.clear();

        Contrat reloaded = contratRepository.findById(contratId).orElseThrow();
        assertThat(reloaded.getPaiements()).hasSize(1);
        assertThat(paiementRepository.findById(removedPaiementId)).isEmpty();
    }
}
