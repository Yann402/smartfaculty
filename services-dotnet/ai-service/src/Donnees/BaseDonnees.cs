using Microsoft.EntityFrameworkCore;
using SmartFaculty.Ia.Commun;
using SmartFaculty.Ia.Evenements;

namespace SmartFaculty.Ia.Donnees;

public class BaseDonnees(DbContextOptions<BaseDonnees> options) : DbContext(options)
{
    public DbSet<ModeleIa> Modeles => Set<ModeleIa>();
    public DbSet<PromptTemplate> Prompts => Set<PromptTemplate>();
    public DbSet<GenerationJob> Jobs => Set<GenerationJob>();
    public DbSet<Outbox> Outbox => Set<Outbox>();
    public DbSet<EvenementTraite> EvenementsTraites => Set<EvenementTraite>();

    protected override void OnModelCreating(ModelBuilder m)
    {
        m.Entity<ModeleIa>().Property(x => x.Id).HasMaxLength(40);
        m.Entity<PromptTemplate>().HasIndex(x => new { x.Type, x.Version }).IsUnique();
        m.Entity<GenerationJob>(e =>
        {
            e.Property(x => x.Id).ValueGeneratedNever();
            e.HasIndex(x => new { x.Statut, x.CreeLe });
            e.HasIndex(x => new { x.DemandeurId, x.CreeLe });
            e.HasOne(x => x.Resultat).WithOne().HasForeignKey<ResultatGeneration>(r => r.JobId);
        });
        m.Entity<ResultatGeneration>().HasKey(x => x.JobId);
        m.Entity<Outbox>().HasIndex(x => x.Id).HasFilter("publie_le is null").HasDatabaseName("ix_outbox_en_attente");
        m.Entity<EvenementTraite>().HasKey(x => x.EventId);
        m.NomsPostgres();
    }
}
