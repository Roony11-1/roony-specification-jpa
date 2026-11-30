package io.github.roony11_1.specification.jpa;

import io.github.roony11_1.specification.jpa.internal.DotPathResolver;
import jakarta.persistence.criteria.Path;

/**
 * Resuelve un path a partir de un identificador con puntos ({@code "a.b"}).
 *
 * <p><strong>Contrato:</strong> si el campo no puede resolverse
 * ({@code null}, en blanco o segmento desconocido), la implementación
 * <strong>debe</strong> lanzar
 * {@link io.github.roony11_1.specification.core.exceptions.FilterException}
 * con código
 * {@link io.github.roony11_1.specification.core.exceptions.FilterErrorCode#INVALID_FIELD}
 * y el campo afectado. El walker no traduce excepciones del resolver:
 * confía en este contrato.</p>
 */
public interface PathResolver 
{
    Path<?> resolve(Path<?> root, String field);

    static PathResolver defaultResolver()
    {
        return new DotPathResolver();
    }
}
