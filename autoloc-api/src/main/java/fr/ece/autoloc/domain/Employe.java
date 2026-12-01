package fr.ece.autoloc.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "employe")
@Getter
@Setter
@NoArgsConstructor
public class Employe {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idEmploye;

    @NotBlank
    @Size(max = 60)
    @Column(nullable = false, length = 60)
    private String nom;

    @NotBlank
    @Size(max = 60)
    @Column(nullable = false, length = 60)
    private String prenom;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RoleEmploye role;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_agence", nullable = false)
    private Agence agence;

    @OneToMany(mappedBy = "employe", fetch = FetchType.LAZY)
    private List<Reservation> reservations = new ArrayList<>();

    public Employe(String nom, String prenom, RoleEmploye role, Agence agence) {
        this.nom = nom;
        this.prenom = prenom;
        this.role = role;
        this.agence = agence;
    }
}
