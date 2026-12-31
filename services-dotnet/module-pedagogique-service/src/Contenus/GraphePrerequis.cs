namespace SmartFaculty.Pedagogique.Contenus;

/// <summary>Les prérequis obligatoires forment un graphe orienté : un cycle rendrait le parcours impossible.</summary>
public static class GraphePrerequis
{
    /// <summary>Ajouter "source exige cible" crée-t-il un cycle ? Oui si, depuis la cible, on peut déjà revenir à la source.</summary>
    public static bool CreeUnCycle(Guid source, Guid cible, IEnumerable<(Guid Source, Guid Cible)> existants)
    {
        var suivants = existants.ToLookup(a => a.Source, a => a.Cible);
        var vus = new HashSet<Guid>();
        var aVisiter = new Stack<Guid>([cible]);
        while (aVisiter.TryPop(out var n))
        {
            if (n == source)
            {
                return true;
            }
            if (vus.Add(n))
            {
                foreach (var s in suivants[n])
                {
                    aVisiter.Push(s);
                }
            }
        }
        return false;
    }
}
