/** Adresses publiques, fixées à la construction. Aucun secret ici : ce fichier est lisible dans le navigateur. */
export const PASSERELLE = import.meta.env.VITE_PASSERELLE_URL ?? 'http://localhost:8080'
export const EMETTEUR_OIDC = import.meta.env.VITE_OIDC_ISSUER ?? 'http://localhost:9000'
