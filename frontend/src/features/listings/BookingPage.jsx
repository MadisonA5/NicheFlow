import {useEffect, useMemo, useState} from 'react'
import {Link, useParams} from 'react-router-dom'
import {getSession} from '../auth/authDataSource'
import {createBooking, getUnavailablePeriods} from './bookingsDataSource'
import {
    formatDateTime,
    localDateTimeToInstant,
    todayInTimeZone,
} from './listingTime'
import useListing from './useListing'

function getHours(start, end, timeZone) {
    if (!start || !end) return 0
    try {
        const startInstant = localDateTimeToInstant(start, timeZone)
        const endInstant = localDateTimeToInstant(end, timeZone)
        return Math.max(0, Math.ceil(
            (endInstant.getTime() - startInstant.getTime()) / 3_600_000,
        ))
    } catch {
        return 0
    }
}

function overlapsUnavailablePeriod(start, end, timeZone, periods) {
    if (!start || !end) return false
    try {
        const startInstant = localDateTimeToInstant(start, timeZone).getTime()
        const endInstant = localDateTimeToInstant(end, timeZone).getTime()
        if (endInstant <= startInstant) return false
        return periods.some((period) =>
            startInstant < Date.parse(period.endTime)
            && Date.parse(period.startTime) < endInstant)
    } catch {
        return false
    }
}

function dateKey(date) {
    return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}`
        + `-${String(date.getDate()).padStart(2, '0')}`
}

function formatDate(value) {
    if (!value) return 'Choose a date'
    return new Intl.DateTimeFormat(undefined, {
        dateStyle: 'medium',
        timeZone: 'UTC',
    }).format(new Date(`${value}T00:00:00Z`))
}

function BookingPage() {
    const {listingId} = useParams()
    const {listing, isLoading, loadError} = useListing(listingId)
    const [checkIn, setCheckIn] = useState('')
    const [checkOut, setCheckOut] = useState('')
    const [checkInTime, setCheckInTime] = useState('')
    const [checkOutTime, setCheckOutTime] = useState('')
    const [availabilityResult, setAvailabilityResult] = useState(null)
    const [calendarMonth, setCalendarMonth] = useState(() => {
        const today = new Date()
        return new Date(today.getFullYear(), today.getMonth(), 1)
    })
    const [message, setMessage] = useState('')
    const [booking, setBooking] = useState(null)
    const [isSubmitting, setIsSubmitting] = useState(false)
    const [timeError, setTimeError] = useState('')
    const session = getSession()
    const timeZone = listing?.timeZone || 'UTC'
    const checkInDateTime = checkIn && checkInTime
        ? `${checkIn}T${checkInTime}`
        : ''
    const checkOutDateTime = checkOut && checkOutTime
        ? `${checkOut}T${checkOutTime}`
        : ''
    const durationHours = getHours(checkInDateTime, checkOutDateTime, timeZone)
    const todayKey = todayInTimeZone(timeZone)
    const listingIdForAvailability = listing?.id
    const availabilityMatchesListing = Boolean(
        listingIdForAvailability
        && availabilityResult?.listingId === listingIdForAvailability,
    )
    const unavailablePeriods = availabilityMatchesListing
        ? availabilityResult.periods
        : []
    const availabilityLoading = !availabilityMatchesListing
    const availabilityError = availabilityMatchesListing
        ? availabilityResult.error
        : ''
    const selectedRangeUnavailable = overlapsUnavailablePeriod(
        checkInDateTime, checkOutDateTime, timeZone, unavailablePeriods,
    )
    const totalPrice = useMemo(() => (
        Number((Number(listing?.price ?? 0) * durationHours).toFixed(2))
    ), [listing?.price, durationHours])
    const formattedRange = useMemo(() => {
        if (!checkInDateTime || !checkOutDateTime) return ''
        try {
            return `${formatDateTime(
                localDateTimeToInstant(checkInDateTime, timeZone), timeZone,
            )} – ${formatDateTime(
                localDateTimeToInstant(checkOutDateTime, timeZone), timeZone,
            )}`
        } catch {
            return ''
        }
    }, [checkInDateTime, checkOutDateTime, timeZone])

    useEffect(() => {
        if (!listingIdForAvailability) return undefined
        let isCurrent = true
        getUnavailablePeriods(listingIdForAvailability)
            .then((periods) => {
                if (isCurrent) setAvailabilityResult({
                    listingId: listingIdForAvailability,
                    periods,
                    error: '',
                })
            })
            .catch((error) => {
                if (isCurrent) setAvailabilityResult({
                    listingId: listingIdForAvailability,
                    periods: [],
                    error: error.message,
                })
            })
        return () => {
            isCurrent = false
        }
    }, [listingIdForAvailability])

    const monthStart = new Date(
        calendarMonth.getFullYear(), calendarMonth.getMonth(), 1,
    )
    const monthLength = new Date(
        calendarMonth.getFullYear(), calendarMonth.getMonth() + 1, 0,
    ).getDate()
    const calendarDays = [
        ...Array((monthStart.getDay() + 6) % 7).fill(null),
        ...Array.from({length: monthLength}, (_, index) =>
            new Date(calendarMonth.getFullYear(),
                calendarMonth.getMonth(), index + 1)),
    ]
    const monthLabel = new Intl.DateTimeFormat(undefined, {
        month: 'long',
        year: 'numeric',
    }).format(calendarMonth)

    function chooseDate(value) {
        if (value === checkIn) {
            clearDates()
            return
        }
        setMessage('')
        setTimeError('')
        if (!checkIn || (checkOut && value < checkIn) || value < checkIn) {
            setCheckIn(value)
            setCheckOut(value)
            setCheckOutTime('')
            return
        }
        setCheckOut(value)
    }

    function clearDates() {
        setCheckIn('')
        setCheckOut('')
        setCheckInTime('')
        setCheckOutTime('')
        setMessage('')
        setTimeError('')
    }

    if (isLoading) {
        return <p className="listing-page-message" role="status">Loading booking details…</p>
    }
    if (loadError) {
        return (
            <main className="listing-page-message">
                <p role="alert">{loadError}</p>
                <Link className="text-link" to="/">Back to explore</Link>
            </main>
        )
    }

    async function handleSubmit(event) {
        event.preventDefault()
        setMessage('')
        setTimeError('')
        if (!checkInDateTime || !checkOutDateTime) {
            setTimeError('Choose a check-in and check-out date and time.')
            return
        }
        let startInstant
        let endInstant
        try {
            startInstant = localDateTimeToInstant(checkInDateTime, timeZone)
            endInstant = localDateTimeToInstant(checkOutDateTime, timeZone)
        } catch (error) {
            setTimeError(error.message)
            return
        }
        if (endInstant <= startInstant) {
            setTimeError('Check-out must be after check-in.')
            return
        }
        if (endInstant.getTime() - startInstant.getTime() < 3_600_000) {
            setTimeError('Bookings must be at least one hour.')
            return
        }
        if (startInstant < new Date()) {
            setTimeError('Check-in must be in the future.')
            return
        }
        if (selectedRangeUnavailable) {
            setTimeError('Your selected time overlaps an unavailable period.')
            return
        }

        setIsSubmitting(true)
        try {
            const createdBooking = await createBooking({
                listingId: listing.id,
                localStartTime: checkInDateTime,
                localEndTime: checkOutDateTime,
            })
            setBooking(createdBooking)
            setMessage(`Booking request submitted. Its current status is ${createdBooking.status.toLowerCase()}.`)
        } catch (error) {
            setMessage(error.message)
        } finally {
            setIsSubmitting(false)
        }
    }

    return (
        <main className="listing-page booking-page">
            <Link className="back-link" to={`/listings/${listing.id}`}>
                ← Back to listing
            </Link>
            <div className="booking-layout">
                <section className="booking-card" aria-labelledby="booking-heading">
                    <p className="eyebrow">Plan your visit</p>
                    <h1 id="booking-heading">Request a booking</h1>
                    <p className="auth-description">
                        Choose check-in and check-out times. Times are in {timeZone}.
                    </p>
                    {!session ? (
                        <p className="preview-note">
                            Sign in with a customer account to request this booking.{' '}
                            <Link to="/sign-in">Sign in</Link>
                        </p>
                    ) : session.user.role !== 'CUSTOMER' ? (
                        <p className="preview-note">
                            Only customer accounts can request bookings.
                        </p>
                    ) : (
                        <p className="preview-note">
                            Submitting creates a pending request. Payment isn’t connected yet.
                        </p>
                    )}

                    <form className="booking-form" onSubmit={handleSubmit}>
                        <div className="booking-calendar" role="group"
                            aria-label="Choose booking dates">
                            <div className="booking-calendar-heading">
                                <button
                                    className="account-action-button"
                                    type="button"
                                    aria-label="Previous month"
                                    disabled={calendarMonth.getFullYear() ===
                                        new Date(`${todayKey}T00:00:00`).getFullYear()
                                        && calendarMonth.getMonth() <=
                                        new Date(`${todayKey}T00:00:00`).getMonth()}
                                    onClick={() => setCalendarMonth((month) =>
                                        new Date(month.getFullYear(),
                                            month.getMonth() - 1, 1))}
                                >
                                    ←
                                </button>
                                <h2>{monthLabel}</h2>
                                <button
                                    className="account-action-button"
                                    type="button"
                                    aria-label="Next month"
                                    onClick={() => setCalendarMonth((month) =>
                                        new Date(month.getFullYear(),
                                            month.getMonth() + 1, 1))}
                                >
                                    →
                                </button>
                            </div>
                            <button type="button"
                                className="account-action-button booking-calendar-clear"
                                disabled={!checkIn || Boolean(booking)}
                                onClick={clearDates}>
                                Clear dates
                            </button>
                            {availabilityLoading ? (
                                <p role="status">Checking availability…</p>
                            ) : availabilityError ? (
                                <p className="booking-validation" role="alert">
                                    Could not load availability: {availabilityError}
                                </p>
                            ) : (
                                <>
                                    <div className="booking-calendar-grid booking-calendar-weekdays"
                                        aria-hidden="true">
                                        {['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun']
                                            .map((day) => <span key={day}>{day}</span>)}
                                    </div>
                                    <div className="booking-calendar-grid">
                                        {calendarDays.map((day, index) => {
                                            if (!day) {
                                                return <span key={`blank-${index}`}
                                                    aria-hidden="true"/>
                                            }
                                            const value = dateKey(day)
                                            const unavailable = unavailablePeriods.some(
                                                (period) => value >= period.startTime.slice(0, 10)
                                                    && value <= period.endTime.slice(0, 10),
                                            )
                                            const selected = value === checkIn || value === checkOut
                                            const inRange = checkIn && checkOut
                                                && value >= checkIn && value <= checkOut
                                            return (
                                                <button
                                                    className={[
                                                        'booking-calendar-day',
                                                        unavailable && 'unavailable',
                                                        selected && 'selected',
                                                        inRange && 'in-range',
                                                    ].filter(Boolean).join(' ')}
                                                    type="button"
                                                    key={value}
                                                    aria-label={`${value}${unavailable
                                                        ? ', has unavailable hours'
                                                        : ''}`}
                                                    aria-pressed={Boolean(selected)}
                                                    disabled={value < todayKey
                                                        || Boolean(booking)}
                                                    onClick={() => chooseDate(value)}
                                                >
                                                    {day.getDate()}
                                                </button>
                                            )
                                        })}
                                    </div>
                                    <div className="booking-calendar-selection">
                                        <p>Check-in <strong>{formatDate(checkIn)}</strong></p>
                                        <p>Check-out <strong>{formatDate(checkOut)}</strong></p>
                                    </div>
                                    <p className="booking-calendar-legend">
                                        Select a date for a same-day booking, or choose a later check-out date. Click your check-in date again to unselect it.
                                    </p>
                                </>
                            )}
                        </div>
                        <div className="booking-time-fields">
                            <label className="auth-field">
                                <span>Check-in time ({timeZone})</span>
                                <input
                                    type="time"
                                    step="3600"
                                    value={checkInTime}
                                    required
                                    disabled={!checkIn || Boolean(booking)}
                                    onChange={(event) => {
                                        setCheckInTime(event.target.value
                                            ? `${event.target.value.slice(0, 2)}:00` : '')
                                        setTimeError('')
                                    }}
                                />
                            </label>
                            <label className="auth-field">
                                <span>Check-out time ({timeZone})</span>
                                <input
                                    type="time"
                                    step="3600"
                                    value={checkOutTime}
                                    required
                                    disabled={!checkOut || Boolean(booking)}
                                    onChange={(event) => {
                                        setCheckOutTime(event.target.value
                                            ? `${event.target.value.slice(0, 2)}:00` : '')
                                        setTimeError('')
                                    }}
                                />
                            </label>
                        </div>
                        {durationHours > 0 && (
                            <p className="booking-duration">
                                Duration: {durationHours} hour{durationHours === 1 ? '' : 's'}
                            </p>
                        )}
                        {timeError && (
                            <p className="booking-validation" role="alert">{timeError}</p>
                        )}
                        {selectedRangeUnavailable && (
                            <p className="booking-validation" role="alert">
                                Your selected time overlaps an unavailable period.
                            </p>
                        )}
                        <button
                            className="auth-submit-button"
                            type="submit"
                            disabled={availabilityLoading || Boolean(availabilityError)
                                || selectedRangeUnavailable || durationHours < 1
                                || !session || session.user.role !== 'CUSTOMER'
                                || isSubmitting || Boolean(booking)}
                        >
                            {isSubmitting ? 'Submitting…'
                                : booking ? 'Request submitted' : 'Request booking'}
                        </button>
                    </form>
                    {message && (
                        <p className={booking ? 'auth-status' : 'booking-validation'}
                            role={booking ? 'status' : 'alert'}>
                            {message}
                            {booking && ` (Request #${booking.id})`}
                        </p>
                    )}
                </section>

                <aside className="booking-summary" aria-label="Booking estimate">
                    <div className={`booking-summary-art ${listing.color}`} aria-hidden="true">
                        <span>{listing.icon}</span>
                    </div>
                    <p className="listing-category">{listing.category}</p>
                    <h2>{listing.title}</h2>
                    <p className="listing-location">{listing.location}</p>
                    <p className="booking-price-line">
                        <span>${listing.price} × {durationHours || '—'} hours</span>
                        <strong>{durationHours ? `$${totalPrice.toFixed(2)}` : '—'}</strong>
                    </p>
                    <p className="booking-total">
                        <span>Estimated total</span>
                        <strong>{durationHours ? `$${totalPrice.toFixed(2)}` : 'Choose times'}</strong>
                    </p>
                    {formattedRange && (
                        <p className="booking-estimate-note">{formattedRange}</p>
                    )}
                </aside>
            </div>
        </main>
    )
}

export default BookingPage
