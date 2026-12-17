# AutoLoc — JPA Association, Fetch & Cascade Strategy

This document records the ORM mapping decisions across the AutoLoc domain model (`fr.ece.autoloc.domain`), covering owning sides, foreign keys, join tables, `FetchType`, `CascadeType`, and `orphanRemoval`.

> **Identifier convention:** Entities retain the original French Workshop 1 identifiers (`Vehicule`, `Agence`, `Client`, `Employe`, `Equipement`, `Reservation`, `Contrat`, `Paiement`, `Maintenance`) consistently across Java code, repositories, DTOs, and MySQL tables. English conceptual equivalents are noted below for cross-reference.

---

## 1. Association Matrix

| Association (French / English) | Mapping & Owning Side | Database Column / Join Table | Fetch | Cascade & Orphan Removal | Justification |
|---|---|---|---|---|---|
| `Contrat ↔ Paiement` (`Contract ↔ Payment`) | Bidirectional `@OneToMany` / `@ManyToOne`; `Paiement.contrat` owns FK (`mappedBy = "contrat"`) | `paiement.id_contrat` (NOT NULL) | `LAZY` | `ALL` + `orphanRemoval = true` on `Contrat.paiements` | Strict composition: a payment cannot exist without its contract. Saving, deleting, or removing a payment from `contrat.paiements` propagates cleanly. |
| `Agence → Vehicule` (`Agency → Vehicle`) | Bidirectional `@OneToMany` / `@ManyToOne`; `Vehicule.agence` owns FK (`mappedBy = "agence"`) | `vehicule.id_agence` (nullable) | `LAZY` | None | Vehicles have an independent lifecycle and can be reassigned; deleting an agency must not delete fleet vehicles. |
| `Agence → Employe` (`Agency → Employee`) | Bidirectional `@OneToMany` / `@ManyToOne`; `Employe.agence` owns FK (`mappedBy = "agence"`) | `employe.id_agence` (NOT NULL) | `LAZY` | None | Employees belong to an agency, but agency lifecycle operations must not silently cascade-delete staff records without explicit HR workflow. |
| `Vehicule ↔ Equipement` (`Vehicle ↔ Equipment`) | Bidirectional `@ManyToMany`; `Vehicule.equipements` owns join table (`Set<Equipement>`, `mappedBy = "vehicules"`) | `vehicule_equipement` (`id_vehicule`, `id_equipement`) | `LAZY` | None | Equipment catalog items (`GPS`, `Climatisation`, etc.) are shared across vehicles. Using `Set` avoids duplicate rows and inefficient bag deletes; deleting a vehicle must not delete shared equipment definitions. |
| `Client → Reservation` (`Customer → Reservation`) | Bidirectional `@OneToMany` / `@ManyToOne`; `Reservation.client` owns FK (`mappedBy = "client"`) | `reservation.id_client` (NOT NULL) | `LAZY` | `PERSIST` on `Client.reservations` | Creating a new customer alongside initial bookings can persist both in one save, while deleting a customer must not erase historical reservation records. |
| `Reservation → Vehicule` (`Reservation → Vehicle`) | Bidirectional `@OneToMany` / `@ManyToOne`; `Reservation.vehicule` owns FK (`mappedBy = "vehicule"`) | `reservation.id_vehicule` (NOT NULL) | `LAZY` | None | A reservation references an existing fleet vehicle; persisting or deleting a reservation must never create or delete the vehicle itself. |
| `Reservation ↔ Contrat` (`Reservation ↔ Contract`) | Bidirectional `@OneToOne`; `Contrat.reservation` owns FK (`mappedBy = "reservation"`) | `contrat.id_reservation` (NOT NULL, UNIQUE) | `LAZY` | `ALL` + `orphanRemoval = true` on `Reservation.contrat` | A contract is strictly tied 1-to-0..1 to its reservation. Lifecycle operations on a reservation (`attachContrat`, persist, remove) propagate to its dependent contract. |
| `Vehicule → Maintenance` (`Vehicle → Maintenance`) | Bidirectional `@OneToMany` / `@ManyToOne`; `Maintenance.vehicule` owns FK (`mappedBy = "vehicule"`) | `maintenance.id_vehicule` (NOT NULL) | `LAZY` | `PERSIST` on `Vehicule.maintenances` | New maintenance logs attached to a vehicle persist automatically with the vehicle, while avoiding automatic `REMOVE` so maintenance audit history is not inadvertently wiped. |
| `Employe → Reservation` (`Employee → Reservation`) | Bidirectional `@OneToMany` / `@ManyToOne`; `Reservation.employe` owns FK (`mappedBy = "employe"`) | `reservation.id_employe` (nullable) | `LAZY` | None | Optional handling agent reference on a reservation; reservations survive employee changes. |

---

## 2. Fetch Strategy: `LAZY` vs `EAGER` (`Contrat → Paiement` Case Study)

| Strategy | Generated SQL Behaviour | Consequence |
|---|---|---|
| `FetchType.LAZY` (Selected) | Loading a `Contrat` executes a single `SELECT ... FROM contrat WHERE id_contrat = ?`. `paiements` is loaded on demand only if accessed inside an active persistence context. | Keeps contract reads lightweight and prevents unexpected join multiplication or N+1 cascades across large graphs. Accessing `getPaiements()` after the transaction closes throws `LazyInitializationException` (enforced cleanly by `spring.jpa.open-in-view=false`). |
| `FetchType.EAGER` (Rejected) | Every `Contrat` query immediately joins or executes follow-up `SELECT` queries against `paiement` (and any transitive eager associations). | Wastes I/O and memory when callers only need contract metadata (`montantTotal`, `valide`), and degrades list queries (`findAll()`) into N+1 query storms. |

### Production Rule for AutoLoc
1. **Default every association to `FetchType.LAZY`**, including `@ManyToOne` and `@OneToOne` (whose JPA default is `EAGER`).
2. **Disable Open-Session-in-View** (`spring.jpa.open-in-view=false`) so accidental lazy loading outside service transactions fails fast during development rather than issuing hidden queries during JSON serialization.
3. **Fetch related data explicitly** using JPQL `JOIN FETCH`, `@EntityGraph`, or dedicated DTO projections (`VehiculeResponse`) inside `@Transactional(readOnly = true)` service methods.

---

## 3. Lombok & Bidirectional Safety

All entities use targeted `@Getter`, `@Setter`, and `@NoArgsConstructor` instead of `@Data`. Using `@Data` (or generated `@EqualsAndHashCode` / `@ToString` including association fields) on bidirectional entities causes infinite recursion (`StackOverflowError`) when Hibernate proxies or bidirectional references traverse `Parent -> Child -> Parent`. Relationship helper methods (`Contrat.addPaiement`, `Contrat.removePaiement`, `Reservation.attachContrat`, `Client.addReservation`, `Vehicule.addEquipement`, `Vehicule.addMaintenance`, `Agence.addEmploye`, `Agence.addVehicule`) synchronize both sides of the object graph in memory before flushing.
