import { useState } from 'react'
import { seConnecter } from '../session/session'
import { Bouton } from '../ui/Bouton'
import { dateLongue } from '../ui/format'

const majuscule = (t: string) => t[0].toUpperCase() + t.slice(1)
const jourSemaine = new Intl.DateTimeFormat('fr', { weekday: 'long' })

/** Première page du cahier : la date soulignée, le titre, puis on commence. */
export function Accueil() {
  const [enCours, setEnCours] = useState(false)
  const [erreur, setErreur] = useState(false)
  const maintenant = new Date()

  async function connexion() {
    setEnCours(true)
    setErreur(false)
    try {
      await seConnecter()
    } catch {
      setErreur(true)
      setEnCours(false)
    }
  }

  return (
    <main className="couverture">
      <div className="couverture-page">
        <p className="couverture-date">{majuscule(`${jourSemaine.format(maintenant)} ${dateLongue(maintenant)}`)}</p>
        <h1>SmartFaculty</h1>
        <p className="couverture-texte">Vos facultés, vos enseignements et vos cours au même endroit.</p>
        <Bouton variante="encre" enCours={enCours} onClick={() => void connexion()}>
          Se connecter
        </Bouton>
        {erreur && <p role="alert">La page de connexion ne répond pas. Réessayez dans un instant.</p>}
      </div>
    </main>
  )
}
