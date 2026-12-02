import {describe, expect, it} from 'vitest'
import {
    formatDateTime,
    instantToLocalDateTime,
    localDateTimeToInstant,
} from './listingTime'

describe('listing-local time conversion', () => {
    it('converts a same-day hourly selection to its instant', () => {
        const start = localDateTimeToInstant(
            '2023-07-15T10:00', 'America/Edmonton',
        )
        const end = localDateTimeToInstant(
            '2023-07-15T11:00', 'America/Edmonton',
        )

        expect(start.toISOString()).toBe('2023-07-15T16:00:00.000Z')
        expect(end.getTime() - start.getTime()).toBe(60 * 60 * 1000)
    })

    it('rejects local times skipped by a daylight-saving transition', () => {
        expect(() => localDateTimeToInstant(
            '2023-03-12T02:30', 'America/Edmonton',
        )).toThrow(/does not exist/)
    })

    it('rejects ambiguous local times during a daylight-saving transition', () => {
        expect(() => localDateTimeToInstant(
            '2023-11-05T01:30', 'America/Edmonton',
        )).toThrow(/ambiguous/)
    })

    it('round-trips an instant through the listing timezone', () => {
        const instant = localDateTimeToInstant(
            '2023-07-15T10:00', 'America/Edmonton',
        )

        expect(instantToLocalDateTime(instant, 'America/Edmonton'))
            .toBe('2023-07-15T10:00')
        expect(formatDateTime(instant, 'America/Edmonton')).toContain('10:00')
    })
})
