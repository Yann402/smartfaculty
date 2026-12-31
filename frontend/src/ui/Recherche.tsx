import { Combobox } from '@base-ui/react/combobox'
import { Check, ChevronDown } from 'lucide-react'

export interface Option {
  value: string
  label: string
}

interface Props {
  id: string
  options: Option[]
  valeur: string
  changer: (valeur: string) => void
  indication?: string
  invalide?: boolean
}

/** Liste où l'on tape pour trouver : utile dès que les choix ne tiennent plus d'un coup d'œil. */
export function Recherche({ id, options, valeur, changer, indication = 'Rechercher', invalide }: Props) {
  return (
    <Combobox.Root
      items={options}
      value={options.find((o) => o.value === valeur) ?? null}
      onValueChange={(o: Option | null) => changer(o?.value ?? '')}
      isItemEqualToValue={(a, b) => a?.value === b?.value}
    >
      <Combobox.InputGroup className="recherche">
        <Combobox.Input id={id} placeholder={indication} aria-invalid={invalide} />
        <Combobox.Trigger aria-label="Ouvrir la liste">
          <ChevronDown />
        </Combobox.Trigger>
      </Combobox.InputGroup>
      <Combobox.Portal>
        <Combobox.Positioner className="flottant" sideOffset={4}>
          <Combobox.Popup className="menu menu-recherche">
            <Combobox.Empty>
              <p className="menu-vide">Aucun résultat</p>
            </Combobox.Empty>
            <Combobox.List>
              {(o: Option) => (
                <Combobox.Item key={o.value} value={o} className="menu-ligne">
                  <span>{o.label}</span>
                  <Combobox.ItemIndicator>
                    <Check aria-hidden />
                  </Combobox.ItemIndicator>
                </Combobox.Item>
              )}
            </Combobox.List>
          </Combobox.Popup>
        </Combobox.Positioner>
      </Combobox.Portal>
    </Combobox.Root>
  )
}
