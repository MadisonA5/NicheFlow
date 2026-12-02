function formatter(timeZone) {
    return new Intl.DateTimeFormat('en-CA', {
        timeZone,
        year: 'numeric',
        month: '2-digit',
        day: '2-digit',
        hour: '2-digit',
        minute: '2-digit',
        hourCycle: 'h23',
    })
}

function partsAt(instant, timeZone) {
    return Object.fromEntries(formatter(timeZone).formatToParts(instant)
        .filter(({type}) => type !== 'literal')
        .map(({type, value}) => [type, Number(value)]))
}

function sameLocalTime(parts, target) {
    return parts.year === target.year
        && parts.month === target.month
        && parts.day === target.day
        && parts.hour === target.hour
        && parts.minute === target.minute
}

export function localDateTimeToInstant(value, timeZone) {
    const match = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})$/.exec(value ?? '')
    if (!match) throw new Error('Choose a valid check-in and check-out time.')

    const [, year, month, day, hour, minute] = match.map(Number)
    const target = {year, month, day, hour, minute}
    const targetUtc = Date.UTC(year, month - 1, day, hour, minute)
    const offsets = new Set()
    for (let hours = -36; hours <= 36; hours += 6) {
        const probe = new Date(targetUtc + hours * 3_600_000)
        const parts = partsAt(probe, timeZone)
        const representedUtc = Date.UTC(parts.year, parts.month - 1,
            parts.day, parts.hour, parts.minute)
        offsets.add(representedUtc - probe.getTime())
    }

    const candidates = [...offsets]
        .map((offset) => new Date(targetUtc - offset))
        .filter((candidate) => sameLocalTime(partsAt(candidate, timeZone), target))
    if (candidates.length !== 1) {
        throw new Error(candidates.length === 0
            ? 'That local time does not exist because of a daylight-saving change.'
            : 'That local time is ambiguous because of a daylight-saving change.')
    }
    return candidates[0]
}

export function instantToLocalDateTime(instant, timeZone) {
    const parts = partsAt(new Date(instant), timeZone)
    return `${parts.year}-${String(parts.month).padStart(2, '0')}`
        + `-${String(parts.day).padStart(2, '0')}T`
        + `${String(parts.hour).padStart(2, '0')}:`
        + String(parts.minute).padStart(2, '0')
}

export function todayInTimeZone(timeZone) {
    return instantToLocalDateTime(new Date(), timeZone).slice(0, 10)
}

export function formatDateTime(value, timeZone) {
    return new Intl.DateTimeFormat(undefined, {
        dateStyle: 'medium',
        timeStyle: 'short',
        timeZone,
    }).format(new Date(value))
}
