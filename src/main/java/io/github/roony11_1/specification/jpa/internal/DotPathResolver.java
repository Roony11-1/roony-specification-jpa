package io.github.roony11_1.specification.jpa.internal;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;
import io.github.roony11_1.specification.jpa.PathResolver;
import jakarta.persistence.criteria.Path;

/**
 * Implementación por defecto de {@link PathResolver}: navega {@code a.b.c}
 * mediante {@link Path#get(String)}.
 *
 * @implNote Interno. No forma parte del contrato estable de roony-specification-jpa.
 *           Puede cambiar sin aviso entre versiones 2.x.
 */
public class DotPathResolver implements PathResolver
{
    public DotPathResolver()
    {

    }

    @Override
    public Path<?> resolve(Path<?> root, String field) 
    {
        if (field == null || field.isBlank())
            throw new FilterException(FilterErrorCode.INVALID_FIELD, field, "field must not be null or blank");

        Path<?> path = root;

        for (String part : field.split("\\."))
        {
            try
            {
                path = path.get(part);
            }
            catch (IllegalArgumentException e)
            {
                throw new FilterException(FilterErrorCode.INVALID_FIELD, field, "unknown path segment: '" + part + "'", e);
            }
        }

        return path;
    }
}
