package io.github.roony11_1.specification.jpa.internal;

import java.util.Locale;

import io.github.roony11_1.specification.core.converter.IValueConverter;
import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;
import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterOperator;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;

/**
 * @implNote Interno. No forma parte del contrato estable de roony-specification-jpa.
 *           Puede cambiar sin aviso entre versiones 2.x.
 */
public class SwitchOperatorDispatcher implements OperatorDispatcher
{
    public SwitchOperatorDispatcher()
    {

    }

    @Override
    public Predicate build(CriteriaBuilder cb, Path<?> path, FilterCondition condition, IValueConverter converter)
    {
        FilterOperator operator = condition.getOperator();
        Class<?> javaType = path.getJavaType();

        try
        {
            return switch (operator)
            {
                case IS_NULL     -> cb.isNull(path);
                case IS_NOT_NULL -> cb.isNotNull(path);
                case IN          -> buildIn(path, condition, converter, javaType);
                case BETWEEN     -> buildBetween(cb, path, condition, converter, javaType);
                case LIKE        -> buildLike(cb, path, condition);
                case ILIKE       -> buildIlike(cb, path, condition);
                case EQ, NE, GT, GTE, LT, LTE -> buildComparison(cb, path, operator, condition, converter, javaType);
            };
        }
        catch (FilterException e)
        {
            throw e;
        }
        catch (RuntimeException e)
        {
            throw new FilterException(FilterErrorCode.INVALID_VALUE, condition.getField(), "cannot build predicate for operator " 
                + operator + " on field '" + condition.getField() + "': " + e.getMessage(), e);
        }
    }

    private Predicate buildIn(Path<?> path, FilterCondition condition, IValueConverter converter, Class<?> javaType)
    {
        Object raw = requireValue(condition, "IN");
        // Acepta texto "1,2,3" y valores ya tipados (Collection/array/escalar)
        return path
            .in(converter.convertList(javaType, raw));
    }

    private Predicate buildBetween(CriteriaBuilder cb, Path<?> path, FilterCondition condition, IValueConverter converter, 
        Class<?> javaType)
    {
        Object low  = requireValue(condition, "BETWEEN");
        Object high = requireValue2(condition, "BETWEEN");
        return cb.between(path.as(Comparable.class),
                toComparable(converter.convertValue(javaType, low)),
                toComparable(converter.convertValue(javaType, high)));
    }

    private Predicate buildComparison(CriteriaBuilder cb, Path<?> path, FilterOperator operator,
        FilterCondition condition, IValueConverter converter, Class<?> javaType)
    {
        Object raw = requireValue(condition, operator.name());
        Object value = converter.convertValue(javaType, raw);

        return switch (operator)
        {
            case EQ  -> cb.equal(path, value);
            case NE  -> cb.notEqual(path, value);
            case GT  -> cb.greaterThan(path.as(Comparable.class), toComparable(value));
            case GTE -> cb.greaterThanOrEqualTo(path.as(Comparable.class), toComparable(value));
            case LT  -> cb.lessThan(path.as(Comparable.class), toComparable(value));
            case LTE -> cb.lessThanOrEqualTo(path.as(Comparable.class), toComparable(value));
            default  -> throw new FilterException(FilterErrorCode.INVALID_OPERATOR, condition.getField(), "unsupported comparison operator: " + operator);
        };
    }

    private Predicate buildLike(CriteriaBuilder cb, Path<?> path, FilterCondition condition)
    {
        Object raw = requireValue(condition, "LIKE");
        return cb
            .like(path.as(String.class), "%" + String.valueOf(raw) + "%");
    }

    private Predicate buildIlike(CriteriaBuilder cb, Path<?> path, FilterCondition condition)
    {
        Object raw = requireValue(condition, "ILIKE");
        return cb
            .like(cb.lower(path.as(String.class)),"%" + String.valueOf(raw).toLowerCase(Locale.ROOT) + "%");
    }

    private Object requireValue(FilterCondition condition, String operatorName)
    {
        Object raw = condition.getValue();

        if (raw == null)
            throw new FilterException(FilterErrorCode.MISSING_VALUE, condition.getField(), operatorName + " requires a value");

        return raw;
    }

    private Object requireValue2(FilterCondition condition, String operatorName)
    {
        Object raw = condition.getValue2();

        if (raw == null)
            throw new FilterException(FilterErrorCode.MISSING_VALUE, condition.getField(), operatorName + " requires a second value");

        return raw;
    }

    @SuppressWarnings({"rawtypes"})
    private Comparable toComparable(Object value)
    {
        return (Comparable) value;
    }
}
