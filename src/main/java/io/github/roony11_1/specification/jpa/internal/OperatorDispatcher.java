package io.github.roony11_1.specification.jpa.internal;

import io.github.roony11_1.specification.core.converter.IValueConverter;
import io.github.roony11_1.specification.core.filter.FilterCondition;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;

/**
 * Construye un {@link Predicate} para una hoja {@link FilterCondition}.
 *
 * @implNote Interno. No forma parte del contrato estable de roony-specification-jpa.
 *           Puede cambiar sin aviso entre versiones 2.x.
 */
public interface OperatorDispatcher 
{
    Predicate build(CriteriaBuilder cb, Path<?> path, FilterCondition condition, IValueConverter converter);
}
