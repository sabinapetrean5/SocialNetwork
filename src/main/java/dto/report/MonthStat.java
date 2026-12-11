package dto.report;

import java.time.YearMonth;

/**
 * Represents the number of friendships created in a month.
 *
 * @param month the calendar month, including the year
 * @param count the number of new friendships
 */
public record MonthStat(YearMonth month, long count) {
}
