using System;
using Microsoft.EntityFrameworkCore.Migrations;
using Npgsql.EntityFrameworkCore.PostgreSQL.Metadata;

#nullable disable

namespace SmartFaculty.Pedagogique.Donnees.Migrations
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
                name: "module_pedagogique",
                columns: table => new
                {
                    id = table.Column<Guid>(type: "uuid", nullable: false),
                    module_id = table.Column<Guid>(type: "uuid", nullable: false),
                    filiere_id = table.Column<Guid>(type: "uuid", nullable: false),
                    faculte_id = table.Column<Guid>(type: "uuid", nullable: false),
                    titre = table.Column<string>(type: "character varying(200)", maxLength: 200, nullable: false),
                    description = table.Column<string>(type: "text", nullable: true),
                    niveau = table.Column<string>(type: "text", nullable: true),
                    statut = table.Column<string>(type: "character varying(30)", maxLength: 30, nullable: false),
                    version_publiee = table.Column<int>(type: "integer", nullable: false),
                    cree_le = table.Column<DateTimeOffset>(type: "timestamp with time zone", nullable: false),
                    modifie_le = table.Column<DateTimeOffset>(type: "timestamp with time zone", nullable: false),
                    xmin = table.Column<uint>(type: "xid", rowVersion: true, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_module_pedagogique", x => x.id);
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
                name: "projection_droit",
                columns: table => new
                {
                    enseignement_id = table.Column<Guid>(type: "uuid", nullable: false),
                    module_id = table.Column<Guid>(type: "uuid", nullable: false),
                    professeur_id = table.Column<Guid>(type: "uuid", nullable: false),
                    actif = table.Column<bool>(type: "boolean", nullable: false),
                    version = table.Column<long>(type: "bigint", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_projection_droit", x => x.enseignement_id);
                });

            migrationBuilder.CreateTable(
                name: "projection_module",
                columns: table => new
                {
                    module_id = table.Column<Guid>(type: "uuid", nullable: false),
                    intitule = table.Column<string>(type: "text", nullable: false),
                    filiere_id = table.Column<Guid>(type: "uuid", nullable: false),
                    faculte_id = table.Column<Guid>(type: "uuid", nullable: false),
                    actif = table.Column<bool>(type: "boolean", nullable: false),
                    version = table.Column<long>(type: "bigint", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_projection_module", x => x.module_id);
                });

            migrationBuilder.CreateTable(
                name: "version_contenu",
                columns: table => new
                {
                    id = table.Column<Guid>(type: "uuid", nullable: false),
                    module_pedagogique_id = table.Column<Guid>(type: "uuid", nullable: false),
                    version = table.Column<int>(type: "integer", nullable: false),
                    statut = table.Column<string>(type: "character varying(30)", maxLength: 30, nullable: false),
                    auteur_id = table.Column<string>(type: "text", nullable: false),
                    date = table.Column<DateTimeOffset>(type: "timestamp with time zone", nullable: false),
                    contenu_public = table.Column<string>(type: "text", nullable: false),
                    corriges = table.Column<string>(type: "text", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_version_contenu", x => x.id);
                });

            migrationBuilder.CreateTable(
                name: "chapitre",
                columns: table => new
                {
                    id = table.Column<Guid>(type: "uuid", nullable: false),
                    module_pedagogique_id = table.Column<Guid>(type: "uuid", nullable: false),
                    description = table.Column<string>(type: "text", nullable: true),
                    titre = table.Column<string>(type: "text", nullable: false),
                    ordre = table.Column<int>(type: "integer", nullable: false),
                    genere_par_ia = table.Column<bool>(type: "boolean", nullable: false),
                    a_reviser = table.Column<bool>(type: "boolean", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_chapitre", x => x.id);
                    table.ForeignKey(
                        name: "FK_chapitre_module_pedagogique_module_pedagogique_id",
                        column: x => x.module_pedagogique_id,
                        principalTable: "module_pedagogique",
                        principalColumn: "id",
                        onDelete: ReferentialAction.Cascade);
                });

            migrationBuilder.CreateTable(
                name: "demande_generation",
                columns: table => new
                {
                    id = table.Column<Guid>(type: "uuid", nullable: false),
                    module_pedagogique_id = table.Column<Guid>(type: "uuid", nullable: false),
                    chapitre_id = table.Column<Guid>(type: "uuid", nullable: true),
                    demandeur_id = table.Column<string>(type: "text", nullable: false),
                    type = table.Column<string>(type: "character varying(30)", maxLength: 30, nullable: false),
                    model_id = table.Column<string>(type: "text", nullable: false),
                    statut = table.Column<string>(type: "character varying(30)", maxLength: 30, nullable: false),
                    proposition = table.Column<string>(type: "text", nullable: true),
                    erreur_code = table.Column<string>(type: "text", nullable: true),
                    erreur_message = table.Column<string>(type: "text", nullable: true),
                    cree_le = table.Column<DateTimeOffset>(type: "timestamp with time zone", nullable: false),
                    termine_le = table.Column<DateTimeOffset>(type: "timestamp with time zone", nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_demande_generation", x => x.id);
                    table.ForeignKey(
                        name: "FK_demande_generation_module_pedagogique_module_pedagogique_id",
                        column: x => x.module_pedagogique_id,
                        principalTable: "module_pedagogique",
                        principalColumn: "id",
                        onDelete: ReferentialAction.Cascade);
                });

            migrationBuilder.CreateTable(
                name: "activite",
                columns: table => new
                {
                    id = table.Column<Guid>(type: "uuid", nullable: false),
                    chapitre_id = table.Column<Guid>(type: "uuid", nullable: false),
                    type = table.Column<string>(type: "character varying(30)", maxLength: 30, nullable: false),
                    consigne = table.Column<string>(type: "text", nullable: true),
                    texte = table.Column<string>(type: "text", nullable: false),
                    corrige = table.Column<string>(type: "text", nullable: true),
                    duree_minutes = table.Column<int>(type: "integer", nullable: true),
                    titre = table.Column<string>(type: "text", nullable: false),
                    ordre = table.Column<int>(type: "integer", nullable: false),
                    genere_par_ia = table.Column<bool>(type: "boolean", nullable: false),
                    a_reviser = table.Column<bool>(type: "boolean", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_activite", x => x.id);
                    table.ForeignKey(
                        name: "FK_activite_chapitre_chapitre_id",
                        column: x => x.chapitre_id,
                        principalTable: "chapitre",
                        principalColumn: "id",
                        onDelete: ReferentialAction.Cascade);
                });

            migrationBuilder.CreateTable(
                name: "objectif",
                columns: table => new
                {
                    id = table.Column<Guid>(type: "uuid", nullable: false),
                    module_pedagogique_id = table.Column<Guid>(type: "uuid", nullable: true),
                    chapitre_id = table.Column<Guid>(type: "uuid", nullable: true),
                    libelle = table.Column<string>(type: "text", nullable: false),
                    description = table.Column<string>(type: "text", nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_objectif", x => x.id);
                    table.ForeignKey(
                        name: "FK_objectif_chapitre_chapitre_id",
                        column: x => x.chapitre_id,
                        principalTable: "chapitre",
                        principalColumn: "id",
                        onDelete: ReferentialAction.Cascade);
                    table.ForeignKey(
                        name: "FK_objectif_module_pedagogique_module_pedagogique_id",
                        column: x => x.module_pedagogique_id,
                        principalTable: "module_pedagogique",
                        principalColumn: "id");
                });

            migrationBuilder.CreateTable(
                name: "prerequis",
                columns: table => new
                {
                    id = table.Column<Guid>(type: "uuid", nullable: false),
                    module_pedagogique_id = table.Column<Guid>(type: "uuid", nullable: true),
                    chapitre_id = table.Column<Guid>(type: "uuid", nullable: true),
                    cible = table.Column<string>(type: "character varying(30)", maxLength: 30, nullable: false),
                    cible_id = table.Column<Guid>(type: "uuid", nullable: true),
                    obligatoire = table.Column<bool>(type: "boolean", nullable: false),
                    description = table.Column<string>(type: "text", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_prerequis", x => x.id);
                    table.ForeignKey(
                        name: "FK_prerequis_chapitre_chapitre_id",
                        column: x => x.chapitre_id,
                        principalTable: "chapitre",
                        principalColumn: "id",
                        onDelete: ReferentialAction.Cascade);
                    table.ForeignKey(
                        name: "FK_prerequis_module_pedagogique_module_pedagogique_id",
                        column: x => x.module_pedagogique_id,
                        principalTable: "module_pedagogique",
                        principalColumn: "id");
                });

            migrationBuilder.CreateTable(
                name: "section",
                columns: table => new
                {
                    id = table.Column<Guid>(type: "uuid", nullable: false),
                    chapitre_id = table.Column<Guid>(type: "uuid", nullable: false),
                    texte = table.Column<string>(type: "text", nullable: false),
                    titre = table.Column<string>(type: "text", nullable: false),
                    ordre = table.Column<int>(type: "integer", nullable: false),
                    genere_par_ia = table.Column<bool>(type: "boolean", nullable: false),
                    a_reviser = table.Column<bool>(type: "boolean", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_section", x => x.id);
                    table.ForeignKey(
                        name: "FK_section_chapitre_chapitre_id",
                        column: x => x.chapitre_id,
                        principalTable: "chapitre",
                        principalColumn: "id",
                        onDelete: ReferentialAction.Cascade);
                });

            migrationBuilder.CreateTable(
                name: "ressource",
                columns: table => new
                {
                    id = table.Column<Guid>(type: "uuid", nullable: false),
                    module_pedagogique_id = table.Column<Guid>(type: "uuid", nullable: true),
                    chapitre_id = table.Column<Guid>(type: "uuid", nullable: true),
                    activite_id = table.Column<Guid>(type: "uuid", nullable: true),
                    type = table.Column<string>(type: "text", nullable: false),
                    titre = table.Column<string>(type: "text", nullable: false),
                    url = table.Column<string>(type: "text", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_ressource", x => x.id);
                    table.ForeignKey(
                        name: "FK_ressource_activite_activite_id",
                        column: x => x.activite_id,
                        principalTable: "activite",
                        principalColumn: "id",
                        onDelete: ReferentialAction.Cascade);
                    table.ForeignKey(
                        name: "FK_ressource_chapitre_chapitre_id",
                        column: x => x.chapitre_id,
                        principalTable: "chapitre",
                        principalColumn: "id",
                        onDelete: ReferentialAction.Cascade);
                    table.ForeignKey(
                        name: "FK_ressource_module_pedagogique_module_pedagogique_id",
                        column: x => x.module_pedagogique_id,
                        principalTable: "module_pedagogique",
                        principalColumn: "id");
                });

            migrationBuilder.CreateIndex(
                name: "IX_activite_chapitre_id",
                table: "activite",
                column: "chapitre_id");

            migrationBuilder.CreateIndex(
                name: "IX_chapitre_module_pedagogique_id",
                table: "chapitre",
                column: "module_pedagogique_id");

            migrationBuilder.CreateIndex(
                name: "IX_demande_generation_module_pedagogique_id_cree_le",
                table: "demande_generation",
                columns: new[] { "module_pedagogique_id", "cree_le" });

            migrationBuilder.CreateIndex(
                name: "IX_module_pedagogique_module_id",
                table: "module_pedagogique",
                column: "module_id",
                unique: true);

            migrationBuilder.CreateIndex(
                name: "IX_objectif_chapitre_id",
                table: "objectif",
                column: "chapitre_id");

            migrationBuilder.CreateIndex(
                name: "IX_objectif_module_pedagogique_id",
                table: "objectif",
                column: "module_pedagogique_id");

            migrationBuilder.CreateIndex(
                name: "ix_outbox_en_attente",
                table: "outbox",
                column: "id",
                filter: "publie_le is null");

            migrationBuilder.CreateIndex(
                name: "IX_prerequis_chapitre_id",
                table: "prerequis",
                column: "chapitre_id");

            migrationBuilder.CreateIndex(
                name: "IX_prerequis_module_pedagogique_id",
                table: "prerequis",
                column: "module_pedagogique_id");

            migrationBuilder.CreateIndex(
                name: "IX_projection_droit_professeur_id_module_id",
                table: "projection_droit",
                columns: new[] { "professeur_id", "module_id" });

            migrationBuilder.CreateIndex(
                name: "IX_ressource_activite_id",
                table: "ressource",
                column: "activite_id");

            migrationBuilder.CreateIndex(
                name: "IX_ressource_chapitre_id",
                table: "ressource",
                column: "chapitre_id");

            migrationBuilder.CreateIndex(
                name: "IX_ressource_module_pedagogique_id",
                table: "ressource",
                column: "module_pedagogique_id");

            migrationBuilder.CreateIndex(
                name: "IX_section_chapitre_id",
                table: "section",
                column: "chapitre_id");

            migrationBuilder.CreateIndex(
                name: "IX_version_contenu_module_pedagogique_id_version",
                table: "version_contenu",
                columns: new[] { "module_pedagogique_id", "version" },
                unique: true);
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.DropTable(
                name: "demande_generation");

            migrationBuilder.DropTable(
                name: "evenement_traite");

            migrationBuilder.DropTable(
                name: "objectif");

            migrationBuilder.DropTable(
                name: "outbox");

            migrationBuilder.DropTable(
                name: "prerequis");

            migrationBuilder.DropTable(
                name: "projection_droit");

            migrationBuilder.DropTable(
                name: "projection_module");

            migrationBuilder.DropTable(
                name: "ressource");

            migrationBuilder.DropTable(
                name: "section");

            migrationBuilder.DropTable(
                name: "version_contenu");

            migrationBuilder.DropTable(
                name: "activite");

            migrationBuilder.DropTable(
                name: "chapitre");

            migrationBuilder.DropTable(
                name: "module_pedagogique");
        }
    }
}
