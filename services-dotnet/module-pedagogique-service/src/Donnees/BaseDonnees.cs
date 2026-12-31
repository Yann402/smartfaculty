using Microsoft.EntityFrameworkCore;
using SmartFaculty.Pedagogique.Commun;
using SmartFaculty.Pedagogique.Evenements;

namespace SmartFaculty.Pedagogique.Donnees;

public class BaseDonnees(DbContextOptions<BaseDonnees> options) : DbContext(options)
{
    public DbSet<ModulePedagogique> Modules => Set<ModulePedagogique>();
    public DbSet<Chapitre> Chapitres => Set<Chapitre>();
    public DbSet<Section> Sections => Set<Section>();
    public DbSet<Activite> Activites => Set<Activite>();
    public DbSet<Prerequis> Prerequis => Set<Prerequis>();
    public DbSet<Objectif> Objectifs => Set<Objectif>();
    public DbSet<Ressource> Ressources => Set<Ressource>();
    public DbSet<VersionContenu> Versions => Set<VersionContenu>();
    public DbSet<DemandeGeneration> Demandes => Set<DemandeGeneration>();
    public DbSet<ProjectionModule> ProjectionsModules => Set<ProjectionModule>();
    public DbSet<ProjectionDroit> ProjectionsDroits => Set<ProjectionDroit>();
    public DbSet<Outbox> Outbox => Set<Outbox>();
    public DbSet<EvenementTraite> EvenementsTraites => Set<EvenementTraite>();

    protected override void OnModelCreating(ModelBuilder m)
    {
        m.Ignore<Contenu>();
        m.Entity<ModulePedagogique>(e =>
        {
            e.HasIndex(x => x.ModuleId).IsUnique();
            e.Property(x => x.Titre).HasMaxLength(200);
            e.HasMany(x => x.Chapitres).WithOne(c => c.Module).HasForeignKey(c => c.ModulePedagogiqueId);
            e.HasMany(x => x.Objectifs).WithOne().HasForeignKey(o => o.ModulePedagogiqueId);
            e.HasMany(x => x.Prerequis).WithOne().HasForeignKey(p => p.ModulePedagogiqueId);
            e.HasMany(x => x.Ressources).WithOne().HasForeignKey(r => r.ModulePedagogiqueId);
            e.Property<uint>("Xmin").IsRowVersion(); // verrou optimiste natif de PostgreSQL
        });
        m.Entity<Chapitre>(e =>
        {
            e.HasMany(x => x.Sections).WithOne(s => s.Chapitre).HasForeignKey(s => s.ChapitreId);
            e.HasMany(x => x.Activites).WithOne(a => a.Chapitre).HasForeignKey(a => a.ChapitreId);
            e.HasMany(x => x.Objectifs).WithOne().HasForeignKey(o => o.ChapitreId).OnDelete(DeleteBehavior.Cascade);
            e.HasMany(x => x.Prerequis).WithOne().HasForeignKey(p => p.ChapitreId).OnDelete(DeleteBehavior.Cascade);
            e.HasMany(x => x.Ressources).WithOne().HasForeignKey(r => r.ChapitreId).OnDelete(DeleteBehavior.Cascade);
        });
        m.Entity<Ressource>().HasOne<Activite>().WithMany().HasForeignKey(r => r.ActiviteId).OnDelete(DeleteBehavior.Cascade);
        m.Entity<VersionContenu>().HasIndex(x => new { x.ModulePedagogiqueId, x.Version }).IsUnique();
        m.Entity<DemandeGeneration>(e =>
        {
            e.HasIndex(x => new { x.ModulePedagogiqueId, x.CreeLe });
            e.HasOne<ModulePedagogique>().WithMany().HasForeignKey(x => x.ModulePedagogiqueId);
        });
        m.Entity<ProjectionModule>().HasKey(x => x.ModuleId);
        m.Entity<ProjectionDroit>(e => { e.HasKey(x => x.EnseignementId); e.HasIndex(x => new { x.ProfesseurId, x.ModuleId }); });
        m.Entity<Outbox>().HasIndex(x => x.Id).HasFilter("publie_le is null").HasDatabaseName("ix_outbox_en_attente");
        m.Entity<EvenementTraite>().HasKey(x => x.EventId);
        // Les identifiants sont fournis par le code : EF ne doit pas prendre un nouvel élément pour un existant
        foreach (var e in m.Model.GetEntityTypes())
        {
            foreach (var p in e.FindPrimaryKey()!.Properties.Where(p => p.ClrType == typeof(Guid)))
            {
                p.ValueGenerated = Microsoft.EntityFrameworkCore.Metadata.ValueGenerated.Never;
            }
        }
        m.NomsPostgres();
        m.Entity<ModulePedagogique>().Property<uint>("Xmin").HasColumnName("xmin");
    }
}
