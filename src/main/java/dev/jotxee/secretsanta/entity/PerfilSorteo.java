package dev.jotxee.secretsanta.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(
    name = "perfil_sorteo",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_usuario_sorteo",
        columnNames = {"usuario_id", "sorteo_id"}
    )
)
@Data
@NoArgsConstructor
public class PerfilSorteo {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sorteo_id", nullable = false)
    private Sorteo sorteo;
    
    @Column(unique = true)
    private String token;
    
    @Column(name = "asignado_a")
    @Convert(converter = EmailEncryptConverter.class)
    private String asignadoA;
    
    @Column(name = "talla_camisa", length = 500)
    private String tallaCamisa;
    
    @Column(name = "talla_pantalon", length = 500)
    private String tallaPantalon;
    
    @Column(name = "talla_zapato", length = 500)
    private String tallaZapato;
    
    @Column(name = "talla_chaqueta", length = 500)
    private String tallaChaqueta;
    
    @Column(columnDefinition = "TEXT")
    private String preferencias;
}
