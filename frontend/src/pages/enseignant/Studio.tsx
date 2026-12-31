import { useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router'
import { useEcriture, useLecture } from '../../api/requetes'
import type { DemandeIa, DetailEspace, ModeleIa, TypeGeneration } from '../../api/types'
import { GENERATIONS } from '../../contenu/libelles'
import { PropositionIa } from '../../contenu/PropositionIa'
import { Bouton } from '../../ui/Bouton'
import { Chargement, Donnees, Vide } from '../../ui/Etats'
import { depuis } from '../../ui/format'
import { Formulaire, type Champ } from '../../ui/Formulaire'
import { Statut } from '../../ui/Statut'
import { useEspace } from './Espace'

const LANGUES = [
  { value: 'fr', label: 'Français' },
  { value: 'en', label: 'Anglais' },
  { value: 'ar', label: 'Arabe' },
]

const surLeModule = (type: unknown) => !!GENERATIONS[type as TypeGeneration]?.surLeModule

/** Demander à gauche, lire à droite. Rien n'entre dans le cours sans un clic de l'enseignant. */
export function Studio() {
  const detail = useEspace()
  const [choisie, setChoisie] = useState<string | null>(null)
  const adresseDemandes = `/api/modules-pedagogiques/${detail.module.id}/generations`
  const demandes = useLecture<DemandeIa[]>(adresseDemandes)
  const modeles = useLecture<ModeleIa[]>('/api/ai/models')
  const courante = choisie ?? demandes.data?.[0]?.id

  if (detail.module.statut === 'ARCHIVE') return <Vide titre="Ce contenu est archivé : l’IA ne peut plus y ajouter de texte." />
  return (
    <div className="studio">
      <div>
        <h2>Demander</h2>
        <Donnees requete={modeles} lignes={4}>
          {(m) => <Demande detail={detail} modeles={m} adresse={adresseDemandes} suivre={setChoisie} />}
        </Donnees>
        <h2>Historique</h2>
        <Donnees requete={demandes} lignes={3}>
          {(liste) =>
            liste.length === 0 ? (
              <p className="discret">Vos demandes apparaîtront ici.</p>
            ) : (
              <ul className="historique">
                {liste.map((d) => (
                  <li key={d.id}>
                    <button type="button" aria-pressed={d.id === courante} onClick={() => setChoisie(d.id)}>
                      <span>
                        <strong>{GENERATIONS[d.type].libelle}</strong>
                        <span className="discret">{nomChapitre(detail, d) ?? 'Tout le module'}, {depuis(d.creeLe)}</span>
                      </span>
                      <Statut valeur={d.statut} />
                    </button>
                  </li>
                ))}
              </ul>
            )
          }
        </Donnees>
      </div>
      <div className="lecture-ia" aria-live="polite">
        <h2>Lire la proposition</h2>
        {courante ? <Reponse key={courante} adresse={`${adresseDemandes}/${courante}`} detail={detail} suivre={setChoisie} /> : <p className="discret">La réponse de l’IA s’affichera ici, avant toute insertion dans le cours.</p>}
      </div>
    </div>
  )
}

const nomChapitre = (detail: DetailEspace, d: DemandeIa) => detail.chapitres.find((c) => c.id === d.chapitreId)?.titre

interface PropsDemande {
  detail: DetailEspace
  modeles: ModeleIa[]
  adresse: string
  suivre: (id: string) => void
}

function Demande({ detail, modeles, adresse, suivre }: PropsDemande) {
  const disponibles = modeles.filter((m) => m.disponible)
  const sansChapitre = detail.chapitres.length === 0
  const types = (Object.keys(GENERATIONS) as TypeGeneration[]).filter((t) => !sansChapitre || surLeModule(t))
  // Un vrai modèle passe avant la simulation quand il est utilisable
  const parDefaut = disponibles.find((m) => m.fournisseur !== 'SIMULE') ?? disponibles[0]
  const champs: Champ[] = [
    { nom: 'type', libelle: 'Contenu', type: 'liste', requis: true, options: types.map((t) => ({ value: t, label: GENERATIONS[t].libelle })), aide: sansChapitre ? 'Les cours, TD, TP et quiz se demandent une fois le plan inséré.' : undefined },
    { nom: 'chapitreId', libelle: 'Chapitre', type: 'liste', requis: true, options: detail.chapitres.map((c) => ({ value: c.id, label: c.titre })), si: (v) => !!v.type && !surLeModule(v.type) },
    { nom: 'modelId', libelle: 'Modèle', type: 'liste', requis: true, options: disponibles.map((m) => ({ value: m.id, label: m.nom })) },
    { nom: 'langue', libelle: 'Langue', type: 'liste', requis: true, options: LANGUES },
    { nom: 'volumeHoraire', libelle: 'Volume en heures', type: 'nombre', min: 1, max: 500 },
    { nom: 'instructions', libelle: 'Vos consignes à l’IA', type: 'long', max: 2000, aide: 'N’écrivez aucune donnée personnelle : ce texte est envoyé au fournisseur du modèle.' },
  ]
  return (
    <Formulaire
      // Le plan inséré débloque les autres contenus : on repart d'un formulaire à jour
      key={String(sansChapitre)}
      champs={champs}
      initiales={{ type: sansChapitre ? 'CHAPTER_PLAN' : 'COURSE', chapitreId: detail.chapitres[0]?.id ?? '', modelId: parDefaut?.id ?? '', langue: 'fr' }}
      action="Demander à l’IA"
      versEcriture={(v) => ({
        methode: 'POST',
        chemin: adresse,
        corps: { ...v, chapitreId: surLeModule(v.type) ? null : v.chapitreId, volumeHoraire: v.volumeHoraire ? Number(v.volumeHoraire) : null, instructions: v.instructions || null },
        succes: 'Demande envoyée',
      })}
      ensuite={(d) => suivre((d as DemandeIa).id)}
    />
  )
}

function Reponse({ adresse, detail, suivre }: { adresse: string; detail: DetailEspace; suivre: (id: string) => void }) {
  const client = useQueryClient()
  const requete = useLecture<DemandeIa>(adresse, { suivre: (d) => (!d || d.statut === 'EN_ATTENTE' ? 1_500 : false) })
  const statut = requete.data?.statut
  const historique = adresse.slice(0, adresse.lastIndexOf('/'))

  // L'historique suit dès que la tâche change d'état
  useEffect(() => {
    if (statut) void client.invalidateQueries({ queryKey: [historique] })
  }, [statut, client, historique])

  return (
    <Donnees requete={requete}>
      {(d) => (
        <>
          <p className="reponse-tete">
            <strong>{GENERATIONS[d.type].libelle}</strong> {nomChapitre(detail, d)} <span className="discret">par {d.modelId}</span>
          </p>
          {d.statut === 'EN_ATTENTE' && (
            <>
              <p>L’IA rédige. Vous pouvez quitter cette page, la réponse sera dans l’historique.</p>
              <Chargement lignes={8} />
            </>
          )}
          {d.statut === 'ECHOUEE' && (
            <div className="encart encart-erreur" role="alert">
              <p>{d.erreurMessage ?? 'La génération a échoué.'}</p>
              <p className="discret">Vous pouvez relancer la demande ou choisir un autre modèle.</p>
            </div>
          )}
          {d.proposition && (
            <>
              <Decision demande={d} adresse={adresse} historique={historique} suivre={suivre} />
              <PropositionIa p={d.proposition} />
            </>
          )}
        </>
      )}
    </Donnees>
  )
}

interface PropsDecision {
  demande: DemandeIa
  adresse: string
  historique: string
  suivre: (id: string) => void
}

function Decision({ demande: d, adresse, historique, suivre }: PropsDecision) {
  const naviguer = useNavigate()
  const insertion = useEcriture()
  const [amelioration, setAmelioration] = useState(false)
  const inserer = () =>
    insertion.mutate(
      { methode: 'POST', chemin: `${adresse}/application`, corps: {}, succes: 'Proposition insérée dans le brouillon' },
      { onSuccess: () => void naviguer(d.chapitreId ? `..?chapitre=${d.chapitreId}` : '..', { relative: 'path' }) },
    )
  return (
    <div className="decision">
      {d.statut === 'TERMINEE' ? (
        <p>Vérifiez les faits, les calculs et les sources. Une fois insérée, chaque partie restera à relire avant publication.</p>
      ) : (
        <p>Cette proposition a déjà été insérée dans le cours.</p>
      )}
      {amelioration ? (
        <Formulaire
          champs={[{ nom: 'instructions', libelle: 'Que faut-il changer ?', type: 'long', requis: true, max: 2000 }]}
          action="Demander une nouvelle version"
          annuler={() => setAmelioration(false)}
          versEcriture={(v) => ({
            methode: 'POST',
            chemin: historique,
            corps: { type: d.type, chapitreId: d.chapitreId, modelId: d.modelId, instructions: v.instructions, ameliorerId: d.id },
            succes: 'Demande envoyée',
          })}
          ensuite={(n) => suivre((n as DemandeIa).id)}
        />
      ) : (
        <div className="actions">
          {d.statut === 'TERMINEE' && (
            <Bouton variante="encre" enCours={insertion.isPending} onClick={inserer}>
              Insérer dans le brouillon
            </Bouton>
          )}
          <Bouton onClick={() => setAmelioration(true)}>Améliorer</Bouton>
        </div>
      )}
    </div>
  )
}
