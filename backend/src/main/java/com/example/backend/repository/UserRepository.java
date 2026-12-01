package com.example.backend.repository;

import com.example.backend.entity.Role;
import com.example.backend.entity.StatutUser;
import com.example.backend.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Integer> {

    // Spring génère la requête à partir du nom : SELECT ... WHERE email = ?
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    List<User> findByStatut(StatutUser statut);

    @Query("""
            select u from User u
            where u.statut = :statut and (
                lower(concat(u.prenom, ' ', u.nom, ' ', coalesce(u.ville, ''))) like :motif escape '!'
                or exists (
                    select e.id from Experience e
                    where e.user = u and e.anneeFin is null and (
                        lower(e.poste) like :motif escape '!'
                        or lower(e.entreprise) like :motif escape '!'
                    )
                )
            )
            """)
    List<User> rechercherDansAnnuaire(@Param("statut") StatutUser statut, @Param("motif") String motif);

    // Nombre de comptes d'un rôle et d'un statut : sert à protéger le dernier administrateur actif
    long countByRoleAndStatut(Role role, StatutUser statut);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<User> findByIdAndStatutNot(Integer id, StatutUser statut);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<User> findByIdAndStatut(Integer id, StatutUser statut);
}
