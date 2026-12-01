package com.example.backend.service;

import com.example.backend.dto.InformationsProfilDto;
import com.example.backend.dto.PreferencesUtilisateurDto;
import com.example.backend.dto.UserRegistrationDto;
import com.example.backend.dto.UserResponseDto;
import com.example.backend.dto.UserUpdateDto;
import com.example.backend.entity.Role;
import com.example.backend.entity.StatutUser;
import com.example.backend.entity.User;
import com.example.backend.messaging.EventProducer;
import com.example.backend.repository.UserRepository;
import com.example.backend.security.AutorisationProfil;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EventProducer eventProducer;
    private final AutorisationProfil autorisationProfil;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, EventProducer eventProducer,
                       AutorisationProfil autorisationProfil) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.eventProducer = eventProducer;
        this.autorisationProfil = autorisationProfil;
    }

    public UserResponseDto createUser(UserRegistrationDto registration) {
        if (registration.getRole() != null && registration.getRole() != Role.ETUDIANT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le rôle doit être ETUDIANT.");
        }

        String password = registration.getMotDePasse();
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le mot de passe dépasse 72 octets.");
        }

        String email = registration.getEmail();
        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet email est déjà utilisé.");
        }

        User user = new User();
        user.setPrenom(registration.getPrenom());
        user.setNom(registration.getNom());
        user.setEmail(email);
        user.setMotDePasse(passwordEncoder.encode(password));
        user.setDateNaissance(registration.getDateNaissance());
        user.setVille(registration.getVille());

        try {
            User savedUser = userRepository.save(user);

            eventProducer.sendUserCreatedEvent(savedUser);

            return toResponseDto(savedUser);
        } catch (DataIntegrityViolationException exception) {
            // Deux inscriptions peuvent passer le premier contrôle en même temps.
            if (userRepository.existsByEmail(email)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet email est déjà utilisé.", exception);
            }
            throw exception;
        }
    }

    public List<UserResponseDto> getAllUsers(String recherche) {
        String texte = recherche.strip().toLowerCase(Locale.ROOT);
        if (texte.isEmpty()) {
            return userRepository.findByStatut(StatutUser.ACTIF).stream()
                    .map(this::toResponseDto)
                    .toList();
        }

        // Les caractères saisis restent littéraux, même quand ils ont un sens spécial pour LIKE.
        String motif = "%" + texte.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        return userRepository.rechercherDansAnnuaire(StatutUser.ACTIF, motif).stream()
                .map(this::toResponseDto)
                .toList();
    }

    public Optional<UserResponseDto> getUserById(Integer id) {
        return userRepository.findById(id)
                .filter(user -> user.getStatut() != StatutUser.SUPPRIME)
                .map(this::toResponseDto);
    }

    public PreferencesUtilisateurDto getPreferences(Integer userId) {
        User utilisateur = autorisationProfil.compteActif(userId);
        return new PreferencesUtilisateurDto(utilisateur.isNotificationsActives());
    }

    @Transactional
    public PreferencesUtilisateurDto updatePreferences(Integer userId, PreferencesUtilisateurDto preferences) {
        User utilisateur = userRepository.findByIdAndStatut(userId, StatutUser.ACTIF)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Compte inconnu ou inactif."));
        utilisateur.setNotificationsActives(preferences.notificationsActives());
        return new PreferencesUtilisateurDto(utilisateur.isNotificationsActives());
    }

    @Transactional
    public UserResponseDto modifierMonProfil(Integer userId, InformationsProfilDto informations) {
        User utilisateur = autorisationProfil.compteActif(userId);
        utilisateur.setPrenom(informations.prenom().strip());
        utilisateur.setNom(informations.nom().strip());
        String ville = informations.ville();
        utilisateur.setVille(ville == null || ville.isBlank() ? null : ville.strip());
        return toResponseDto(utilisateur);
    }

    @Transactional
    public UserResponseDto updateUser(Integer acteurId, Integer id, UserUpdateDto update) {
        autorisationProfil.verifierGestionCompte(acteurId, id);
        User user = findUserForWrite(id);
        user.setPrenom(update.prenom());
        user.setNom(update.nom());
        user.setVille(update.ville());
        user.setDateNaissance(update.dateNaissance());
        user.setNotificationsActives(update.notificationsActives());
        return toResponseDto(user);
    }

    @Transactional
    public void deleteUser(Integer acteurId, Integer id) {
        autorisationProfil.verifierGestionCompte(acteurId, id);
        User user = findUserForWrite(id);
        user.setStatut(StatutUser.SUPPRIME);
        user.setDeletedAt(LocalDateTime.now());
    }

    private User findUserForWrite(Integer id) {
        return userRepository.findByIdAndStatutNot(id, StatutUser.SUPPRIME)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable."));
    }

    private UserResponseDto toResponseDto(User user) {
        return new UserResponseDto(
                user.getId(),
                user.getPrenom(),
                user.getNom(),
                user.getEmail(),
                user.getVille(),
                user.getRole(),
                user.getStatut(),
                user.getCreatedAt()
        );
    }
}
