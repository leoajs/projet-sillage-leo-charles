import {
  AfterViewChecked, ChangeDetectorRef, Component, ElementRef, EventEmitter, Input,
  OnChanges, OnDestroy, Output, SimpleChanges, ViewChild, inject,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { Utilisateur } from '../../modeles/utilisateur';
import { initiales, normaliserVille } from '../../outils/format';
import { Avatar } from '../avatar/avatar';
import { LienProfil } from '../lien-profil/lien-profil';

// Nombre de membres dans une ville
export interface VilleMembres {
  ville: string;
  nombre: number;
}

// Position des principales villes sur le dessin de la carte (même repère que le contour).
const POSITIONS: Record<string, { x: number; y: number }> = {
  paris: { x: 302, y: 147 },
  nanterre: { x: 296, y: 146 },
  lille: { x: 330, y: 45 },
  amiens: { x: 300, y: 87 },
  rouen: { x: 252, y: 114 },
  caen: { x: 193, y: 129 },
  reims: { x: 369, y: 124 },
  metz: { x: 455, y: 132 },
  nancy: { x: 455, y: 157 },
  strasbourg: { x: 518, y: 164 },
  mulhouse: { x: 502, y: 212 },
  brest: { x: 28, y: 175 },
  rennes: { x: 141, y: 191 },
  'le mans': { x: 216, y: 197 },
  orleans: { x: 284, y: 203 },
  angers: { x: 186, y: 228 },
  tours: { x: 236, y: 233 },
  nantes: { x: 146, y: 242 },
  dijon: { x: 410, y: 237 },
  besancon: { x: 449, y: 241 },
  poitiers: { x: 222, y: 280 },
  limoges: { x: 258, y: 323 },
  'clermont-ferrand': { x: 332, y: 326 },
  lyon: { x: 402, y: 327 },
  'saint-etienne': { x: 384, y: 346 },
  grenoble: { x: 437, y: 360 },
  bordeaux: { x: 185, y: 381 },
  toulouse: { x: 266, y: 452 },
  montpellier: { x: 363, y: 452 },
  pau: { x: 193, y: 470 },
  marseille: { x: 423, y: 470 },
  toulon: { x: 445, y: 480 },
  nice: { x: 498, y: 447 },
  perpignan: { x: 324, y: 505 },
  ajaccio: { x: 558, y: 550 },
};

interface PointVille extends VilleMembres {
  x: number;
  y: number;
  rayon: number;
}

@Component({
  selector: 'app-carte-france',
  imports: [Avatar, LienProfil, RouterLink],
  templateUrl: './carte-france.html',
  styleUrl: './carte-france.scss',
})
export class CarteFrance implements OnChanges, OnDestroy, AfterViewChecked {
  @Input() villes: VilleMembres[] = [];
  @Input() villeChoisie = '';
  @Input() membres: Utilisateur[] = [];
  @Output() villeSelectionnee = new EventEmitter<string>();
  @ViewChild('boutonRetour', { static: true }) private boutonRetour!: ElementRef<HTMLButtonElement>;

  private readonly detecteur = inject(ChangeDetectorRef);
  private readonly mouvementReduit = typeof matchMedia === 'function'
    ? matchMedia('(prefers-reduced-motion: reduce)')
    : null;
  private minuteur?: ReturnType<typeof setTimeout>;
  private focusRetour = false;

  // Contour simplifié de la France métropolitaine et de la Corse
  readonly contour =
    'M310 18 L336 35 L374 81 L402 73 L402 93 L440 107 L464 112 L488 128 L536 141 L520 168 L512 222 L486 229 L452 305 L488 319 L473 365 L488 418 L508 442 L472 479 L444 481 L424 476 L392 464 L368 455 L336 476 L330 499 L335 519 L276 516 L236 499 L208 505 L136 467 L150 452 L158 394 L160 331 L160 305 L122 261 L122 241 L96 226 L32 209 L18 177 L40 160 L88 151 L144 160 L144 128 L132 99 L158 102 L164 119 L216 113 L256 84 L272 70 L272 29 Z';
  readonly corse = 'M584 487 L590 539 L576 582 L552 551 L558 510 Z';

  groupes: PointVille[][] = [];
  groupeOuvert: PointVille[] | null = null;
  echelle = 1;
  origine = { x: 0, y: 0 };

  readonly dureeCamera = 650;
  readonly dureeFondu = 300;
  readonly initiales = initiales;
  pointActif?: PointVille;
  vueVille: { ville: string; membres: Utilisateur[] } | null = null;
  sortie = false;

  ngOnChanges(changements: SimpleChanges): void {
    if (changements['villes']) this.regrouperVilles();
    if (changements['villeChoisie']) this.changerVue();
    if (changements['membres'] && this.vueVille && this.vueVille.ville === this.villeChoisie) {
      this.vueVille.membres = this.membres;
    }
  }

  ngOnDestroy(): void {
    clearTimeout(this.minuteur);
  }

  private changerVue(): void {
    clearTimeout(this.minuteur);
    if (!this.vueVille) {
      this.afficherVille();
      return;
    }

    // L'ancienne liste reste en place jusqu'à la fin du fondu.
    this.sortie = true;
    this.attendre(this.dureeFondu, () => {
      this.vueVille = null;
      this.sortie = false;
      this.afficherVille();
    });
  }

  private afficherVille(): void {
    const groupe = this.groupes.find(points => points.some(point => point.ville === this.villeChoisie));
    this.pointActif = groupe?.find(point => point.ville === this.villeChoisie);
    this.cadrer(groupe ?? null);
    if (!this.villeChoisie) return;

    this.attendre(this.pointActif ? this.dureeCamera : 0, () => {
      this.vueVille = { ville: this.villeChoisie, membres: this.membres };
    });
  }

  private attendre(duree: number, suite: () => void): void {
    if (!duree || this.mouvementReduit?.matches) {
      suite();
      return;
    }
    this.minuteur = setTimeout(() => {
      suite();
      this.detecteur.markForCheck();
    }, duree);
  }

  private regrouperVilles(): void {
    const maximum = Math.max(1, ...this.villes.map(v => v.nombre));
    this.groupes = [];
    for (const ville of this.villes) {
      const position = POSITIONS[normaliserVille(ville.ville)];
      if (!position) continue;

      const point = { ...ville, ...position, rayon: 7 + 7 * ville.nombre / maximum };
      const voisins = this.groupes.filter(groupe => groupe.some(p =>
        Math.hypot(p.x - point.x, p.y - point.y) < 38
      ));
      this.groupes = this.groupes.filter(groupe => !voisins.includes(groupe));
      const groupe = [...voisins.flat(), point].sort((a, b) => b.nombre - a.nombre);
      this.groupes.push(groupe);
    }
    this.groupes.sort((a, b) => b[0].nombre - a[0].nombre);
  }

  private cadrer(groupe: PointVille[] | null): void {
    this.groupeOuvert = groupe;
    this.echelle = 1;
    this.origine = { x: 0, y: 0 };
    if (!groupe) return;

    if (this.pointActif) {
      this.echelle = 13;
      this.origine = {
        x: this.pointActif.x * this.echelle - 305,
        y: this.pointActif.y * this.echelle - 300,
      };
      return;
    }

    const xs = groupe.map(p => p.x);
    const ys = groupe.map(p => p.y);
    const largeur = Math.max(...xs) - Math.min(...xs);
    const hauteur = Math.max(...ys) - Math.min(...ys);
    this.echelle = Math.min(10, 390 / Math.max(1, largeur), 360 / Math.max(1, hauteur));
    this.origine = {
      x: (Math.min(...xs) + largeur / 2) * this.echelle - 305,
      y: (Math.min(...ys) + hauteur / 2) * this.echelle - 300,
    };
  }

  pointsVisibles(): PointVille[][] {
    const groupes = this.groupeOuvert ? this.groupeOuvert.map(p => [p]) : this.groupes;
    // Le dernier élément du SVG est dessiné au premier plan.
    return [...groupes].sort((a, b) =>
      Number(a.some(p => p.ville === this.villeChoisie)) - Number(b.some(p => p.ville === this.villeChoisie))
    );
  }

  ouvrir(groupe: PointVille[]): void {
    if (groupe.length > 1) {
      this.cadrer(groupe);
      return;
    }
    this.villeSelectionnee.emit(groupe[0].ville);
    this.focusRetour = true;
  }

  ngAfterViewChecked(): void {
    if (this.focusRetour && this.villeChoisie) {
      this.focusRetour = false;
      this.boutonRetour.nativeElement.focus({ preventScroll: true });
    }
  }

  retour(): void {
    if (this.villeChoisie) this.villeSelectionnee.emit('');
    else if (!this.vueVille) this.cadrer(null);
  }
}
