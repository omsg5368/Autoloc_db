package fr.ece.autoloc.service;

import fr.ece.autoloc.domain.Agence;
import fr.ece.autoloc.domain.Vehicule;
import fr.ece.autoloc.repository.AgenceRepository;
import fr.ece.autoloc.repository.VehiculeRepository;
import fr.ece.autoloc.web.dto.VehiculeRequest;
import fr.ece.autoloc.web.dto.VehiculeResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

@Service
@Transactional(readOnly = true)
public class VehiculeService {

    private final VehiculeRepository vehiculeRepository;
    private final AgenceRepository agenceRepository;

    public VehiculeService(VehiculeRepository vehiculeRepository, AgenceRepository agenceRepository) {
        this.vehiculeRepository = vehiculeRepository;
        this.agenceRepository = agenceRepository;
    }

    public List<VehiculeResponse> findAll() {
        return vehiculeRepository.findAll().stream()
                .map(VehiculeResponse::from)
                .toList();
    }

    public VehiculeResponse findById(Long id) {
        Vehicule vehicule = vehiculeRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Vehicule not found"));
        return VehiculeResponse.from(vehicule);
    }

    @Transactional
    public VehiculeResponse create(VehiculeRequest request) {
        Vehicule vehicule = new Vehicule(
                request.immatriculation(),
                request.marque(),
                request.modele(),
                request.categorie(),
                request.tarifJournalier(),
                request.statut()
        );

        if (request.idAgence() != null) {
            Agence agence = agenceRepository.findById(request.idAgence())
                    .orElseThrow(() -> new NoSuchElementException("Agence not found"));
            vehicule.setAgence(agence);
        }

        return VehiculeResponse.from(vehiculeRepository.save(vehicule));
    }
}
