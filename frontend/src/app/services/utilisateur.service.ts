import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApercuProfil, Experience, Formation, InformationsProfil, NouvelleExperience, NouvelleFormation, Utilisateur } from '../modeles/utilisateur';

@Injectable({ providedIn: 'root' })
export class UtilisateurService {
  private http = inject(HttpClient);

  // GET /users : l'annuaire des comptes actifs
  lister(recherche = ''): Observable<Utilisateur[]> {
    return this.http.get<Utilisateur[]>('/users', { params: recherche ? { q: recherche } : {} });
  }

  consulter(userId: number): Observable<Utilisateur> {
    return this.http.get<Utilisateur>(`/users/${userId}`);
  }

  modifierMonProfil(informations: InformationsProfil): Observable<Utilisateur> {
    return this.http.patch<Utilisateur>('/users/me/profil', informations);
  }

  apercu(userId: number): Observable<ApercuProfil> {
    return this.http.get<ApercuProfil>(`/api/users/${userId}/apercu`);
  }

  // GET /api/users/{id}/experiences
  experiences(userId: number): Observable<Experience[]> {
    return this.http.get<Experience[]>(`/api/users/${userId}/experiences`);
  }

  ajouterExperience(userId: number, experience: NouvelleExperience): Observable<Experience> {
    return this.http.post<Experience>(`/api/users/${userId}/experiences`, experience);
  }

  modifierExperience(userId: number, experienceId: number, experience: NouvelleExperience): Observable<Experience> {
    return this.http.put<Experience>(`/api/users/${userId}/experiences/${experienceId}`, experience);
  }

  supprimerExperience(userId: number, experienceId: number): Observable<void> {
    return this.http.delete<void>(`/api/users/${userId}/experiences/${experienceId}`);
  }

  // GET /api/users/{id}/formations
  formations(userId: number): Observable<Formation[]> {
    return this.http.get<Formation[]>(`/api/users/${userId}/formations`);
  }

  ajouterFormation(userId: number, formation: NouvelleFormation): Observable<Formation> {
    return this.http.post<Formation>(`/api/users/${userId}/formations`, formation);
  }

  modifierFormation(userId: number, formationId: number, formation: NouvelleFormation): Observable<Formation> {
    return this.http.put<Formation>(`/api/users/${userId}/formations/${formationId}`, formation);
  }

  supprimerFormation(userId: number, formationId: number): Observable<void> {
    return this.http.delete<void>(`/api/users/${userId}/formations/${formationId}`);
  }
}
