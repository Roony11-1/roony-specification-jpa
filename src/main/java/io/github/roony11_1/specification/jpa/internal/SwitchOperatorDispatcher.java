
package io.github.roony11_1.specification.jpa.internal;

import java.util.Locale;

import io.github.roony11_1.specification.core.converter.IValueConverter;
import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;
import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterOperator;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;

/**
 * @implNote Interno. No forma parte del contrato estable de roony-specification-jpa.
 *           Puede cambiar sin aviso entre versiones 2.x.
 */
public class SwitchOperatorDispatcher implements OperatorDispatcher
{
    @Override
    public Predicate build(
        CriteriaBuilder cb,
        Path<?> path,
        FilterCondition condition,
        IValueConverter converter)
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
                case EQ, NE, GT, GTE, LT, LTE ->
                    buildComparison(cb, path, operator, condition, converter, javaType);
            };
        }
        catch (FilterException e)
        {
            throw e;
        }
        catch (RuntimeException e)
        {
            throw new FilterException(
                FilterErrorCode.INVALID_VALUE,
                condition.getField(),
                "cannot build predicate for operator "
                    + operator + " on field '" + condition.getField()
                    + "': " + e.getMessage(),
                e
            );
        }
    }

    private Predicate buildIn(
        Path<?> path,
        FilterCondition condition,
        IValueConverter converter,
        Class<?> javaType)
    {
        Object raw = requireValue(condition, "IN");

        return path.in(converter.convertList(javaType, raw));
    }

    private Predicate buildBetween(
        CriteriaBuilder cb,
        Path<?> path,
        FilterCondition condition,
        IValueConverter converter,
        Class<?> javaType)
    {
        Object lower = converter.convertValue(
            javaType,
            requireValue(condition, "BETWEEN")
        );

        Object upper = converter.convertValue(
            javaType,
            requireValue2(condition, "BETWEEN")
        );

        return comparableOperation(
            javaType,
            path,
            (expression, low, high) -> cb.between(expression, low, high),
            lower,
            upper
        );
    }

    private Predicate buildComparison(
        CriteriaBuilder cb,
        Path<?> path,
        FilterOperator operator,
        FilterCondition condition,
        IValueConverter converter,
        Class<?> javaType)
    {
        Object raw = requireValue(condition, operator.name());
        Object value = converter.convertValue(javaType, raw);

        return switch (operator)
        {
            case EQ -> cb.equal(path, value);
            case NE -> cb.notEqual(path, value);
            case GT -> comparableOperation(javaType, path,
                (expression, v) -> cb.greaterThan(expression, v), value);
            case GTE -> comparableOperation(javaType, path,
                (expression, v) -> cb.greaterThanOrEqualTo(expression, v), value);
            case LT -> comparableOperation(javaType, path,
                (expression, v) -> cb.lessThan(expression, v), value);
            case LTE -> comparableOperation(javaType, path,
                (expression, v) -> cb.lessThanOrEqualTo(expression, v), value);
            default -> throw new FilterException(
                FilterErrorCode.INVALID_OPERATOR,
                condition.getField(),
                "unsupported comparison operator: " + operator
            );
        };
    }

    private Predicate buildLike(
        CriteriaBuilder cb,
        Path<?> path,
        FilterCondition condition)
    {
        Object raw = requireValue(condition, "LIKE");

        return cb.like(
            path.as(String.class),
            "%" + String.valueOf(raw) + "%"
        );
    }

    private Predicate buildIlike(
        CriteriaBuilder cb,
        Path<?> path,
        FilterCondition condition)
    {
        Object raw = requireValue(condition, "ILIKE");

        return cb.like(
            cb.lower(path.as(String.class)),
            "%" + String.valueOf(raw).toLowerCase(Locale.ROOT) + "%"
        );
    }

    private <T extends Comparable<? super T>> Predicate comparableOperation(
        Class<?> javaType,
        Path<?> path,
        BetweenOperation<T> operation,
        Object lower,
        Object upper)
    {
        Class<T> type = comparableType(javaType);
        Expression<T> expression = path.as(type);

        return operation.apply(
            expression,
            type.cast(lower),
            type.cast(upper)
        );
    }

    private <T extends Comparable<? super T>> Predicate comparableOperation(
        Class<?> javaType,
        Path<?> path,
        ComparisonOperation<T> operation,
        Object value)
    {
        Class<T> type = comparableType(javaType);
        Expression<T> expression = path.as(type);

        return operation.apply(expression, type.cast(value));
    }

    @SuppressWarnings("unchecked")
    private <T extends Comparable<? super T>> Class<T> comparableType(Class<?> javaType)
    {
        return (Class<T>) javaType;
    }

    @FunctionalInterface
    private interface BetweenOperation<T extends Comparable<? super T>>
    {
        Predicate apply(Expression<T> expression, T lower, T upper);
    }

    @FunctionalInterface
    private interface ComparisonOperation<T extends Comparable<? super T>>
    {
        Predicate apply(Expression<T> expression, T value);
    }

    private Object requireValue(FilterCondition condition, String operatorName)
    {
        Object raw = condition.getValue();

        if (raw == null)
        {
            throw new FilterException(
                FilterErrorCode.MISSING_VALUE,
                condition.getField(),
                operatorName + " requires a value"
            );
        }

        return raw;
    }

    private Object requireValue2(FilterCondition condition, String operatorName)
    {
        Object raw = condition.getValue2();

        if (raw == null)
        {
            throw new FilterException(
                FilterErrorCode.MISSING_VALUE,
                condition.getField(),
                operatorName + " requires a second value"
            );
        }

        return raw;
    }
}