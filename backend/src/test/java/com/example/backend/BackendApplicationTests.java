package com.example.backend;

import com.example.backend.dto.UserResponseDto;
import com.example.backend.entity.Experience;
import com.example.backend.entity.StatutUser;
import com.example.backend.entity.User;
import com.example.backend.repository.UserRepository;
import com.example.backend.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class BackendApplicationTests {

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Test
    void contextLoads() {
    }

    @Test
    @Transactional
    void rechercheAnnuaireFiltreLesExperiencesEnCoursEtLesMembresActifs() {
        User analyste = ajouterMembre("Analyste", StatutUser.ACTIF, "Data Analyst", "Airbus", null);
        User scientifique = ajouterMembre("Scientifique", StatutUser.ACTIF, "Data Scientist", "Autre entreprise", null);
        User ancien = ajouterMembre("Ancien", StatutUser.ACTIF, "Data Analyst", "Airbus", (short) 2025);
        User suspendu = ajouterMembre("Suspendu", StatutUser.SUSPENDU, "Data Analyst", "Airbus", null);
        ajouterExperience(analyste, "Data Engineer", "Airbus", null);
        userRepository.flush();

        assertThat(userService.getAllUsers("  DATA ").stream().map(UserResponseDto::id))
                .contains(analyste.getId(), scientifique.getId())
                .doesNotContain(ancien.getId(), suspendu.getId());

        assertThat(userService.getAllUsers("Data Analyst").stream().map(UserResponseDto::id))
                .contains(analyste.getId())
                .doesNotContain(scientifique.getId(), ancien.getId(), suspendu.getId());

        List<Integer> membresAirbus = userService.getAllUsers("Airbus").stream().map(UserResponseDto::id).toList();
        assertThat(membresAirbus).containsOnlyOnce(analyste.getId())
                .doesNotContain(scientifique.getId(), ancien.getId(), suspendu.getId());

        assertThat(userService.getAllUsers("Camille Ancien Paris").stream().map(UserResponseDto::id))
                .contains(ancien.getId());
    }

    private User ajouterMembre(String nom, StatutUser statut, String poste, String entreprise, Short anneeFin) {
        User membre = new User();
        membre.setPrenom("Camille");
        membre.setNom(nom);
        membre.setVille("Paris");
        membre.setEmail(UUID.randomUUID() + "@example.test");
        membre.setMotDePasse("test");
        membre.setStatut(statut);
        ajouterExperience(membre, poste, entreprise, anneeFin);
        return userRepository.save(membre);
    }

    private void ajouterExperience(User membre, String poste, String entreprise, Short anneeFin) {
        Experience experience = new Experience();
        experience.setPoste(poste);
        experience.setEntreprise(entreprise);
        experience.setAnneeDebut((short) 2024);
        experience.setAnneeFin(anneeFin);
        membre.addExperience(experience);
    }
}
