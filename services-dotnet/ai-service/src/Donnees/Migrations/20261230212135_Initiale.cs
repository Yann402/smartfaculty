using System;
using Microsoft.EntityFrameworkCore.Migrations;
using Npgsql.EntityFrameworkCore.PostgreSQL.Metadata;

#nullable disable

namespace SmartFaculty.Ia.Donnees.Migrations
{
    /// <inheritdoc />
    public partial class Initiale : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.CreateTable(
                name: "evenement_traite",
                columns: table => new
                {
                    event_id = table.Column<Guid>(type: "uuid", nullable: false),
                    traite_le = table.Column<DateTimeOffset>(type: "timestamp with time zone", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_evenement_traite", x => x.event_id);
                });

            migrationBuilder.CreateTable(
                name: "generation_job",
                columns: table => new
                {
                    id = table.Column<Guid>(type: "uuid", nullable: false),
                    correlation_id = table.Column<string>(type: "text", nullable: false),
                    demandeur_id = table.Column<string>(type: "text", nullable: false),
                    cible_id = table.Column<Guid>(type: "uuid", nullable: true),
                    type = table.Column<string>(type: "character varying(30)", maxLength: 30, nullable: false),
                    modele_id = table.Column<string>(type: "text", nullable: false),
                    parametres = table.Column<string>(type: "text", nullable: false),
                    job_precedent_id = table.Column<Guid>(type: "uuid", nullable: true),
                    prompt_version = table.Column<int>(type: "integer", nullable: true),
                    statut = table.Column<string>(type: "character varying(30)", maxLength: 30, nullable: false),
                    erreur_code = table.Column<string>(type: "text", nullable: true),
                    erreur_message = table.Column<string>(type: "text", nullable: true),
                    cree_le = table.Column<DateTimeOffset>(type: "timestamp with time zone", nullable: false),
                    demarre_le = table.Column<DateTimeOffset>(type: "timestamp with time zone", nullable: true),
                    termine_le = table.Column<DateTimeOffset>(type: "timestamp with time zone", nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_generation_job", x => x.id);
                });

            migrationBuilder.CreateTable(
                name: "modele_ia",
                columns: table => new
                {
                    id = table.Column<string>(type: "character varying(40)", maxLength: 40, nullable: false),
                    nom = table.Column<string>(type: "text", nullable: false),
                    fournisseur = table.Column<string>(type: "character varying(30)", maxLength: 30, nullable: false),
                    endpoint = table.Column<string>(type: "text", nullable: false),
                    modele = table.Column<string>(type: "text", nullable: false),
                    actif = table.Column<bool>(type: "boolean", nullable: false),
                    reference_secret = table.Column<string>(type: "text", nullable: true),
                    max_tokens = table.Column<int>(type: "integer", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_modele_ia", x => x.id);
                });

            migrationBuilder.CreateTable(
                name: "outbox",
                columns: table => new
                {
                    id = table.Column<long>(type: "bigint", nullable: false)
                        .Annotation("Npgsql:ValueGenerationStrategy", NpgsqlValueGenerationStrategy.IdentityByDefaultColumn),
                    event_id = table.Column<Guid>(type: "uuid", nullable: false),
                    topic = table.Column<string>(type: "text", nullable: false),
                    aggregate_id = table.Column<Guid>(type: "uuid", nullable: false),
                    contenu = table.Column<string>(type: "text", nullable: false),
                    cree_le = table.Column<DateTimeOffset>(type: "timestamp with time zone", nullable: false),
                    publie_le = table.Column<DateTimeOffset>(type: "timestamp with time zone", nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_outbox", x => x.id);
                });

            migrationBuilder.CreateTable(
                name: "prompt_template",
                columns: table => new
                {
                    id = table.Column<Guid>(type: "uuid", nullable: false),
                    type = table.Column<string>(type: "character varying(30)", maxLength: 30, nullable: false),
                    version = table.Column<int>(type: "integer", nullable: false),
                    template = table.Column<string>(type: "text", nullable: false),
                    schema = table.Column<string>(type: "text", nullable: false),
                    actif = table.Column<bool>(type: "boolean", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_prompt_template", x => x.id);
                });

            migrationBuilder.CreateTable(
                name: "resultat_generation",
                columns: table => new
                {
                    job_id = table.Column<Guid>(type: "uuid", nullable: false),
                    contenu = table.Column<string>(type: "text", nullable: false),
                    valide = table.Column<bool>(type: "boolean", nullable: false),
                    tokens_entree = table.Column<int>(type: "integer", nullable: true),
                    tokens_sortie = table.Column<int>(type: "integer", nullable: true),
                    latence_ms = table.Column<long>(type: "bigint", nullable: false),
                    cout = table.Column<decimal>(type: "numeric", nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_resultat_generation", x => x.job_id);
                    table.ForeignKey(
                        name: "FK_resultat_generation_generation_job_job_id",
                        column: x => x.job_id,
                        principalTable: "generation_job",
                        principalColumn: "id",
                        onDelete: ReferentialAction.Cascade);
                });

            migrationBuilder.CreateIndex(
                name: "IX_generation_job_demandeur_id_cree_le",
                table: "generation_job",
                columns: new[] { "demandeur_id", "cree_le" });

            migrationBuilder.CreateIndex(
                name: "IX_generation_job_statut_cree_le",
                table: "generation_job",
                columns: new[] { "statut", "cree_le" });

            migrationBuilder.CreateIndex(
                name: "ix_outbox_en_attente",
                table: "outbox",
                column: "id",
                filter: "publie_le is null");

            migrationBuilder.CreateIndex(
                name: "IX_prompt_template_type_version",
                table: "prompt_template",
                columns: new[] { "type", "version" },
                unique: true);
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.DropTable(
                name: "evenement_traite");

            migrationBuilder.DropTable(
                name: "modele_ia");

            migrationBuilder.DropTable(
                name: "outbox");

            migrationBuilder.DropTable(
                name: "prompt_template");

            migrationBuilder.DropTable(
                name: "resultat_generation");

            migrationBuilder.DropTable(
                name: "generation_job");
        }
    }
}
