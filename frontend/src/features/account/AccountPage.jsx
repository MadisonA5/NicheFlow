import {useEffect, useState} from 'react'
import {Link} from 'react-router-dom'
import {getSession} from '../auth/authDataSource'
import {
    acceptBooking,
    completeBooking,
    declineBooking,
    deactivateListing,
    getAccount,
    reactivateListing,
    updateListing,
} from './accountDataSource'
import {
    createBlackout,
    deleteBlackout,
    listBlackouts,
} from '../listings/blackoutsDataSource'
import ListingPhotoManager from '../listings/ListingPhotoManager'
import {createReview, listReviewsForBooking} from '../reviews/reviewsDataSource'
import {getBookingAccessInstructions} from '../listings/bookingsDataSource'

const categories = ['Workspace', 'Outdoor', 'Events', 'Services', 'Other']

const emptyBlackoutForm = {startDate: '', endDate: '', reason: ''}

const emptyReviewForm = {rating: '5', comment: ''}

function formatDateTime(value, timeZone) {
    return new Intl.DateTimeFormat(undefined, {
        dateStyle: 'medium',
        timeStyle: 'short',
        timeZone: timeZone || undefined,
    }).format(new Date(value))
}

function toUtcMidnight(date) {
    return `${date}T00:00:00Z`
}

function reviewsAboutCustomer(reviews, booking) {
    return reviews.filter((review) => review.revieweeId === booking.customerId)
}

function reviewsAboutListing(reviews, booking) {
    return reviews.filter((review) => review.revieweeId !== booking.customerId)
}

function ReviewGroup({heading, reviews, callerId}) {
    return (
        <div className="account-reviews-group">
            <h4>{heading}</h4>
            <ul className="account-reviews-list">
                {reviews.map((review) => (
                    <li key={review.id}>
                        <span>
                            {'★'.repeat(review.rating)}
                            {'☆'.repeat(5 - review.rating)}
                            {review.reviewerId === callerId && (
                                <span className="account-reviews-own-badge">
                                    Your review
                                </span>
                            )}
                            {review.comment && (
                                <span> — {review.comment}</span>
                            )}
                        </span>
                    </li>
                ))}
                {reviews.length === 0 && (
                    <li className="account-reviews-empty">No review yet.</li>
                )}
            </ul>
        </div>
    )
}

async function toggleExpandable({
    id, expandedId, setExpandedId, cache, setCache, setError, onExpand, fetchFn,
}) {
    if (expandedId === id) {
        setExpandedId(null)
        return
    }

    setExpandedId(id)
    setError('')
    if (onExpand) onExpand()

    if (cache[id]) {
        return
    }

    try {
        const result = await fetchFn(id)
        setCache((current) => ({...current, [id]: result}))
    } catch (error) {
        setError(error.message)
    }
}

function AccountPage() {
    const session = getSession()
    const [account, setAccount] = useState(null)
    const [isLoading, setIsLoading] = useState(true)
    const [loadError, setLoadError] = useState('')
    const [requiresSignIn, setRequiresSignIn] = useState(false)
    const [editingListingId, setEditingListingId] = useState(null)
    const [editForm, setEditForm] = useState(null)
    const [confirmDeactivateId, setConfirmDeactivateId] = useState(null)
    const [workingListingId, setWorkingListingId] = useState(null)
    const [actionError, setActionError] = useState('')
    const [workingBookingId, setWorkingBookingId] = useState(null)
    const [workingBookingAction, setWorkingBookingAction] = useState('')
    const [bookingActionError, setBookingActionError] = useState('')
    const [expandedBlackoutsListingId, setExpandedBlackoutsListingId] = useState(null)
    const [blackoutsByListingId, setBlackoutsByListingId] = useState({})
    const [blackoutForm, setBlackoutForm] = useState(emptyBlackoutForm)
    const [blackoutError, setBlackoutError] = useState('')
    const [workingBlackoutListingId, setWorkingBlackoutListingId] = useState(null)
    const [expandedReviewBookingId, setExpandedReviewBookingId] = useState(null)
    const [reviewsByBookingId, setReviewsByBookingId] = useState({})
    const [reviewFormByBookingId, setReviewFormByBookingId] = useState({})
    const [reviewError, setReviewError] = useState('')
    const [workingReviewBookingId, setWorkingReviewBookingId] = useState(null)
    const [expandedAccessInstructionsBookingId, setExpandedAccessInstructionsBookingId] =
        useState(null)
    const [accessInstructionsByBookingId, setAccessInstructionsByBookingId] =
        useState({})
    const [accessInstructionsError, setAccessInstructionsError] = useState('')
    const [loadingAccessInstructionsBookingId, setLoadingAccessInstructionsBookingId] =
        useState(null)

    useEffect(() => {
        let isCurrent = true
        getAccount()
            .then((result) => {
                if (isCurrent) setAccount(result)
            })
            .catch((error) => {
                if (isCurrent) {
                    setLoadError(error.message)
                    setRequiresSignIn(error.status === 401)
                }
            })
            .finally(() => {
                if (isCurrent) setIsLoading(false)
            })

        return () => {
            isCurrent = false
        }
    }, [])

    function startEditing(listing) {
        setEditingListingId(listing.id)
        setEditForm({
            title: listing.title,
            category: listing.category,
            price: String(listing.price),
            location: listing.location,
            description: listing.description,
            accessInstructions: listing.accessInstructions ?? '',
            timeZone: listing.timeZone ?? 'UTC',
        })
        setConfirmDeactivateId(null)
        setActionError('')
    }

    function handleEditChange(event) {
        const {name, value} = event.target
        setEditForm((current) => ({...current, [name]: value}))
    }

    async function handleSaveListing(event, listingId) {
        event.preventDefault()
        setWorkingListingId(listingId)
        setActionError('')
        try {
            const updated = await updateListing(listingId, editForm)
            const managedListing = {
                ...updated,
                accessInstructions: editForm.accessInstructions,
            }
            setAccount((current) => ({
                ...current,
                listings: current.listings.map((listing) =>
                    listing.id === listingId ? managedListing : listing),
            }))
            setEditingListingId(null)
            setEditForm(null)
        } catch (error) {
            setActionError(error.message)
        } finally {
            setWorkingListingId(null)
        }
    }

    async function handleDeactivateListing(listingId) {
        setWorkingListingId(listingId)
        setActionError('')
        try {
            const updated = await deactivateListing(listingId)
            setAccount((current) => ({
                ...current,
                listings: current.listings.map((listing) =>
                    listing.id === listingId ? updated : listing),
            }))
            setConfirmDeactivateId(null)
        } catch (error) {
            setActionError(error.message)
        } finally {
            setWorkingListingId(null)
        }
    }

    async function handleReactivateListing(listingId) {
        setWorkingListingId(listingId)
        setActionError('')
        try {
            const updated = await reactivateListing(listingId)
            setAccount((current) => ({
                ...current,
                listings: current.listings.map((listing) =>
                    listing.id === listingId ? updated : listing),
            }))
        } catch (error) {
            setActionError(error.message)
        } finally {
            setWorkingListingId(null)
        }
    }

    async function handleBookingTransition(bookingId, transitionFn, action) {
        setWorkingBookingId(bookingId)
        setWorkingBookingAction(action)
        setBookingActionError('')
        try {
            const updated = await transitionFn(bookingId)
            setAccount((current) => ({
                ...current,
                bookings: current.bookings.map((booking) =>
                    booking.id === bookingId
                        ? {...booking, status: updated.status}
                        : booking),
            }))
        } catch (error) {
            setBookingActionError(error.message)
        } finally {
            setWorkingBookingId(null)
            setWorkingBookingAction('')
        }
    }

    function toggleBlackouts(listing) {
        return toggleExpandable({
            id: listing.id,
            expandedId: expandedBlackoutsListingId,
            setExpandedId: setExpandedBlackoutsListingId,
            cache: blackoutsByListingId,
            setCache: setBlackoutsByListingId,
            setError: setBlackoutError,
            onExpand: () => setBlackoutForm(emptyBlackoutForm),
            fetchFn: listBlackouts,
        })
    }

    function handleBlackoutFormChange(event) {
        const {name, value} = event.target
        setBlackoutForm((current) => ({...current, [name]: value}))
    }

    async function handleAddBlackout(event, listingId) {
        event.preventDefault()
        setWorkingBlackoutListingId(listingId)
        setBlackoutError('')
        try {
            const created = await createBlackout(listingId, {
                startTime: toUtcMidnight(blackoutForm.startDate),
                endTime: toUtcMidnight(blackoutForm.endDate),
                reason: blackoutForm.reason || null,
            })
            setBlackoutsByListingId((current) => ({
                ...current,
                [listingId]: [...(current[listingId] ?? []), created],
            }))
            setBlackoutForm(emptyBlackoutForm)
        } catch (error) {
            setBlackoutError(error.message)
        } finally {
            setWorkingBlackoutListingId(null)
        }
    }

    async function handleRemoveBlackout(listingId, blackoutId) {
        setWorkingBlackoutListingId(listingId)
        setBlackoutError('')
        try {
            await deleteBlackout(listingId, blackoutId)
            setBlackoutsByListingId((current) => ({
                ...current,
                [listingId]: (current[listingId] ?? [])
                    .filter((blackout) => blackout.id !== blackoutId),
            }))
        } catch (error) {
            setBlackoutError(error.message)
        } finally {
            setWorkingBlackoutListingId(null)
        }
    }

    function toggleReview(booking) {
        return toggleExpandable({
            id: booking.id,
            expandedId: expandedReviewBookingId,
            setExpandedId: setExpandedReviewBookingId,
            cache: reviewsByBookingId,
            setCache: setReviewsByBookingId,
            setError: setReviewError,
            onExpand: () => setReviewFormByBookingId((current) => ({
                ...current,
                [booking.id]: current[booking.id] ?? emptyReviewForm,
            })),
            fetchFn: listReviewsForBooking,
        })
    }

    function handleReviewFormChange(event, bookingId) {
        const {name, value} = event.target
        setReviewFormByBookingId((current) => ({
            ...current,
            [bookingId]: {...(current[bookingId] ?? emptyReviewForm), [name]: value},
        }))
    }

    async function handleAddReview(event, bookingId) {
        event.preventDefault()
        setWorkingReviewBookingId(bookingId)
        setReviewError('')
        try {
            const form = reviewFormByBookingId[bookingId] ?? emptyReviewForm
            const created = await createReview(bookingId, {
                rating: Number(form.rating),
                comment: form.comment || null,
            })
            setReviewsByBookingId((current) => ({
                ...current,
                [bookingId]: [...(current[bookingId] ?? []), created],
            }))
            setAccount((current) => ({
                ...current,
                bookings: current.bookings.map((booking) =>
                    booking.id === bookingId
                        ? {...booking, reviewedByCaller: true}
                        : booking),
            }))
        } catch (error) {
            setReviewError(error.message)
        } finally {
            setWorkingReviewBookingId(null)
        }

    }

    async function toggleAccessInstructions(bookingId) {
        if (expandedAccessInstructionsBookingId === bookingId) {
            setExpandedAccessInstructionsBookingId(null)
            return
        }

        setExpandedAccessInstructionsBookingId(bookingId)
        setAccessInstructionsError('')
        if (Object.prototype.hasOwnProperty.call(
            accessInstructionsByBookingId, bookingId)) {
            return
        }

        setLoadingAccessInstructionsBookingId(bookingId)
        try {
            const instructions = await getBookingAccessInstructions(bookingId)
            setAccessInstructionsByBookingId((current) => ({
                ...current,
                [bookingId]: instructions,
            }))
        } catch (error) {
            setAccessInstructionsError(error.message)
        } finally {
            setLoadingAccessInstructionsBookingId(null)
        }
    }

    if (!session) {
        return (
            <main className="listing-page-message">
                <p role="status">Sign in to view your account.</p>
                <Link className="text-link" to="/sign-in">Sign in</Link>
            </main>
        )
    }

    return (
        <main className="account-page">
            <div className="account-heading">
                <Link className="back-link" to="/">← Back to explore</Link>
                <p className="eyebrow">Your NicheFlow activity</p>
                <h1>My account</h1>
                <p className="account-email">{session.user.email}</p>
            </div>

            {isLoading ? (
                <p className="empty-results" role="status">Loading your account…</p>
            ) : loadError ? (
                <>
                    <p className="empty-results" role="alert">{loadError}</p>
                    {requiresSignIn && (
                        <Link className="text-link" to="/sign-in">Sign in again</Link>
                    )}
                </>
            ) : (
                <>
                    {session.user.role === 'SUPPLIER' && (
                        <section className="account-section" aria-labelledby="my-listings-heading">
                            <div className="account-section-heading">
                                <h2 id="my-listings-heading">My listings</h2>
                                <Link className="booking-link" to="/listings/new">
                                    Create listing
                                </Link>
                            </div>
                            {account.listings.length === 0 ? (
                                <p className="empty-results" role="status">
                                    You haven’t created any listings yet.
                                </p>
                            ) : (
                                <div className="account-list">
                                    {account.listings.map((listing) => (
                                        <article className="account-item" key={listing.id}>
                                            {editingListingId === listing.id ? (
                                                <form
                                                    className="account-edit-form"
                                                    aria-label={`Edit ${listing.title}`}
                                                    onSubmit={(event) =>
                                                        handleSaveListing(event, listing.id)}
                                                >
                                                    <label className="auth-field">
                                                        <span>Listing title</span>
                                                        <input name="title" value={editForm.title}
                                                            maxLength={255} required
                                                            onChange={handleEditChange}/>
                                                    </label>
                                                    <label className="auth-field">
                                                        <span>Category</span>
                                                        <select name="category" value={editForm.category}
                                                            required onChange={handleEditChange}>
                                                            {!categories.includes(editForm.category) && (
                                                                <option value={editForm.category}>
                                                                    {editForm.category}
                                                                </option>
                                                            )}
                                                            {categories.map((category) => (
                                                                <option key={category} value={category}>
                                                                    {category}
                                                                </option>
                                                            ))}
                                                        </select>
                                                    </label>
                                                    <label className="auth-field">
                                                        <span>Price per hour ($)</span>
                                                        <input name="price" type="number" min="0"
                                                            max="99999999.99" step="0.01"
                                                            value={editForm.price} required
                                                            onChange={handleEditChange}/>
                                                    </label>
                                                    <label className="auth-field">
                                                        <span>Listing time zone</span>
                                                        <input name="timeZone" value={editForm.timeZone}
                                                            maxLength={64} required
                                                            onChange={handleEditChange}/>
                                                        <small>
                                                            Use an IANA zone, such as America/Edmonton.
                                                        </small>
                                                    </label>
                                                    <label className="auth-field">
                                                        <span>Location</span>
                                                        <input name="location" value={editForm.location}
                                                            maxLength={255} required
                                                            onChange={handleEditChange}/>
                                                    </label>
                                                    <label className="auth-field">
                                                        <span>Description</span>
                                                        <textarea name="description"
                                                            value={editForm.description}
                                                            maxLength={2000} rows={4} required
                                                            onChange={handleEditChange}/>
                                                    </label>
                                                    <label className="auth-field">
                                                        <span>Access instructions for booked customers (optional)</span>
                                                        <textarea name="accessInstructions"
                                                            value={editForm.accessInstructions}
                                                            maxLength={1000} rows={4}
                                                            aria-label="Access instructions for booked customers (optional)"
                                                            onChange={handleEditChange}/>
                                                        <small>
                                                            Only the customer on a confirmed or completed booking can view these.
                                                        </small>
                                                    </label>
                                                    <div className="account-listing-actions">
                                                        <button className="booking-link" type="submit"
                                                            disabled={workingListingId === listing.id}>
                                                            {workingListingId === listing.id
                                                                ? 'Saving…'
                                                                : 'Save changes'}
                                                        </button>
                                                        <button className="account-action-button"
                                                            type="button"
                                                            onClick={() => {
                                                                setEditingListingId(null)
                                                                setEditForm(null)
                                                                setActionError('')
                                                            }}>
                                                            Cancel
                                                        </button>
                                                    </div>
                                                </form>
                                            ) : (
                                                <>
                                                    <div>
                                                        <p className="listing-category">
                                                            {listing.category}
                                                        </p>
                                                        <h3>{listing.title}</h3>
                                                        <p>{listing.location} · ${listing.price} / hour</p>
                                                    </div>
                                                    <div className="account-listing-controls">
                                                        <span className={listing.active
                                                            ? 'account-status active'
                                                            : 'account-status'}>
                                                            {listing.active ? 'Active' : 'Inactive'}
                                                        </span>
                                                        <div className="account-listing-actions">
                                                            <button className="account-action-button"
                                                                type="button"
                                                                onClick={() => startEditing(listing)}>
                                                                Edit
                                                            </button>
                                                            {listing.active && (
                                                                <button
                                                                    className="account-action-button danger"
                                                                    type="button"
                                                                    onClick={() => {
                                                                        setConfirmDeactivateId(listing.id)
                                                                        setActionError('')
                                                                    }}>
                                                                    Deactivate
                                                                </button>
                                                            )}
                                                            {!listing.active && (
                                                                <button
                                                                    className="account-action-button"
                                                                    type="button"
                                                                    disabled={workingListingId === listing.id}
                                                                    onClick={() =>
                                                                        handleReactivateListing(listing.id)}>
                                                                    {workingListingId === listing.id
                                                                        ? 'Reactivating…'
                                                                        : 'Reactivate'}
                                                                </button>
                                                            )}
                                                            <button className="account-action-button"
                                                                type="button"
                                                                disabled={!listing.active}
                                                                title={listing.active ? undefined :
                                                                    'Reactivate this listing to manage blackout dates.'}
                                                                onClick={() => toggleBlackouts(listing)}>
                                                                Blackout dates
                                                            </button>
                                                        </div>
                                                        {listing.active && expandedBlackoutsListingId === listing.id && (
                                                            <div className="account-blackouts-panel">
                                                                <ul className="account-blackouts-list">
                                                                    {(blackoutsByListingId[listing.id] ?? [])
                                                                        .map((blackout) => (
                                                                        <li key={blackout.id}>
                                                                            <span>
                                                                                {formatDateTime(blackout.startTime)}
                                                                                {' – '}
                                                                                {formatDateTime(blackout.endTime)}
                                                                                {blackout.reason && (
                                                                                    <span> ({blackout.reason})</span>
                                                                                )}
                                                                            </span>
                                                                            <button
                                                                                className="account-action-button danger"
                                                                                type="button"
                                                                                disabled={workingBlackoutListingId ===
                                                                                    listing.id}
                                                                                onClick={() =>
                                                                                    handleRemoveBlackout(
                                                                                        listing.id, blackout.id)}>
                                                                                Remove
                                                                            </button>
                                                                        </li>
                                                                    ))}
                                                                    {(blackoutsByListingId[listing.id] ?? [])
                                                                        .length === 0 && (
                                                                        <li className="account-blackouts-empty">
                                                                            No blackout dates yet.
                                                                        </li>
                                                                    )}
                                                                </ul>
                                                                <form
                                                                    aria-label={`Add blackout to ${listing.title}`}
                                                                    onSubmit={(event) =>
                                                                        handleAddBlackout(event, listing.id)}
                                                                >
                                                                    <label className="auth-field">
                                                                        <span>Start date</span>
                                                                        <input name="startDate" type="date"
                                                                            value={blackoutForm.startDate} required
                                                                            onChange={handleBlackoutFormChange}/>
                                                                    </label>
                                                                    <label className="auth-field">
                                                                        <span>End date</span>
                                                                        <input name="endDate" type="date"
                                                                            value={blackoutForm.endDate} required
                                                                            onChange={handleBlackoutFormChange}/>
                                                                    </label>
                                                                    <label className="auth-field">
                                                                        <span>Reason (optional)</span>
                                                                        <input name="reason" type="text"
                                                                            maxLength={255}
                                                                            value={blackoutForm.reason}
                                                                            onChange={handleBlackoutFormChange}/>
                                                                    </label>
                                                                    <button className="booking-link" type="submit"
                                                                        disabled={workingBlackoutListingId ===
                                                                            listing.id}>
                                                                        {workingBlackoutListingId === listing.id
                                                                            ? 'Adding…'
                                                                            : 'Add blackout'}
                                                                    </button>
                                                                </form>
                                                                {blackoutError && (
                                                                    <p className="booking-validation" role="alert">
                                                                        {blackoutError}
                                                                    </p>
                                                                )}
                                                            </div>
                                                        )}
                                                        {confirmDeactivateId === listing.id && (
                                                            <div className="account-deactivate-confirm">
                                                                <p>This hides the listing from customers.</p>
                                                                <button
                                                                    className="account-action-button danger"
                                                                    type="button"
                                                                    disabled={workingListingId === listing.id}
                                                                    onClick={() =>
                                                                        handleDeactivateListing(listing.id)}>
                                                                    {workingListingId === listing.id
                                                                        ? 'Deactivating…'
                                                                        : 'Confirm deactivate'}
                                                                </button>
                                                                <button className="account-action-button"
                                                                    type="button"
                                                                    onClick={() =>
                                                                        setConfirmDeactivateId(null)}>
                                                                    Keep active
                                                                </button>
                                                            </div>
                                                        )}
                                                        {listing.active && (
                                                            <ListingPhotoManager
                                                                listingId={listing.id}
                                                                listingTitle={listing.title}
                                                            />
                                                        )}
                                                    </div>
                                                </>
                                            )}
                                        </article>
                                    ))}
                                </div>
                            )}
                            {actionError && (
                                <p className="booking-validation" role="alert">{actionError}</p>
                            )}
                        </section>
                    )}

                    <section className="account-section" aria-labelledby="my-bookings-heading">
                        <h2 id="my-bookings-heading">
                            {session.user.role === 'SUPPLIER' ? 'Bookings on my listings' : 'My bookings'}
                        </h2>
                        {account.bookings.length === 0 ? (
                            <p className="empty-results" role="status">
                                {session.user.role === 'SUPPLIER'
                                    ? 'Your listings don’t have any booking requests yet.'
                                    : 'You haven’t made any bookings yet.'}
                            </p>
                        ) : (
                            <div className="account-list">
                                {account.bookings.map((booking) => (
                                    <article className="account-item" key={booking.id}>
                                        <div>
                                            <p className="listing-category">
                                                Booking #{booking.id}
                                                {session.user.role === 'SUPPLIER' &&
                                                    ` · ${booking.customerName || 'Customer name unavailable'}`}
                                            </p>
                                            {session.user.role === 'SUPPLIER' && (
                                                <p className="listing-rating">
                                                    {booking.customerAverageRating != null
                                                        ? `★ ${booking.customerAverageRating.toFixed(1)} `
                                                            + `(${booking.customerReviewCount} reviews from other suppliers)`
                                                        : 'No reviews from other suppliers yet'}
                                                </p>
                                            )}
                                            {session.user.role === 'SUPPLIER' &&
                                                booking.callerCustomerAverageRating != null && (
                                                <p className="listing-rating">
                                                    Your ratings: ★ {
                                                        booking.callerCustomerAverageRating.toFixed(1)
                                                    }/5 ({booking.callerCustomerReviewCount} {
                                                        booking.callerCustomerReviewCount === 1
                                                            ? 'review' : 'reviews'
                                                    })
                                                </p>
                                            )}
                                            <h3>{booking.listingTitle}</h3>
                                            <p>{booking.location} · ${booking.price} / hour</p>
                                            <p>
                                                {formatDateTime(booking.startTime, booking.timeZone)} –{' '}
                                                {formatDateTime(booking.endTime, booking.timeZone)}
                                            </p>
                                            {booking.totalPrice != null && (
                                                <p className="account-booking-total">
                                                    <strong>
                                                        {`Booking total: $${Number(
                                                            booking.totalPrice,
                                                        ).toFixed(2)}`}
                                                    </strong>
                                                </p>
                                            )}
                                        </div>
                                        <div className="account-listing-controls">
                                            <div className="account-listing-actions">
                                            <span className={`account-status ${booking.status.toLowerCase()}`}>
                                                {booking.status.toLowerCase()}
                                            </span>
                                            {session.user.role === 'SUPPLIER' &&
                                                booking.status === 'PENDING' && (
                                                    <button
                                                        className="account-action-button booking-status-action"
                                                        type="button"
                                                        disabled={workingBookingId === booking.id}
                                                        onClick={() =>
                                                            handleBookingTransition(
                                                                booking.id, acceptBooking,
                                                                'accept')}>
                                                        {workingBookingId === booking.id
                                                        && workingBookingAction === 'accept'
                                                        ? 'Accepting…'
                                                        : 'Accept booking'}
                                                    </button>
                                                )}
                                            {session.user.role === 'SUPPLIER' &&
                                                booking.status === 'PENDING' && (
                                                    <button
                                                        className="account-action-button booking-status-action"
                                                        type="button"
                                                        disabled={workingBookingId === booking.id}
                                                        onClick={() =>
                                                        handleBookingTransition(
                                                            booking.id, declineBooking,
                                                            'decline')}>
                                                        {workingBookingId === booking.id
                                                        && workingBookingAction === 'decline'
                                                        ? 'Declining…'
                                                        : 'Decline booking'}
                                                    </button>
                                                )}
                                            {session.user.role === 'SUPPLIER' &&
                                                booking.status === 'CONFIRMED' && (
                                                    <button
                                                        className="account-action-button booking-status-action"
                                                        type="button"
                                                        disabled={workingBookingId === booking.id}
                                                        onClick={() =>
                                                            handleBookingTransition(
                                                                booking.id, completeBooking,
                                                                'complete')}>
                                                        {workingBookingId === booking.id
                                                        && workingBookingAction === 'complete'
                                                        ? 'Completing…'
                                                            : 'Mark complete'}
                                                    </button>
                                                )}
                                            {session.user.role === 'CUSTOMER' &&
                                                ['CONFIRMED', 'COMPLETED'].includes(booking.status) && (
                                                <button
                                                    className="account-action-button booking-status-action"
                                                    type="button"
                                                    onClick={() =>
                                                        toggleAccessInstructions(booking.id)}>
                                                    {expandedAccessInstructionsBookingId === booking.id
                                                        ? 'Hide access instructions'
                                                        : 'View access instructions'}
                                                </button>
                                            )}
                                            {booking.status === 'COMPLETED' && (
                                                <button
                                                    className="account-action-button booking-status-action"
                                                    type="button"
                                                    onClick={() => toggleReview(booking)}>
                                                    {booking.reviewedByCaller
                                                        ? 'See reviews'
                                                        : session.user.role === 'SUPPLIER'
                                                            ? 'Review customer'
                                                            : 'Review supplier'}
                                                </button>
                                            )}
                                            {session.user.role === 'CUSTOMER' &&
                                            expandedAccessInstructionsBookingId === booking.id && (
                                            <div className="account-access-instructions">
                                                <h4>Access instructions</h4>
                                                {loadingAccessInstructionsBookingId === booking.id ? (
                                                    <p role="status">Loading instructions…</p>
                                                ) : accessInstructionsError ? (
                                                    <p role="alert">{accessInstructionsError}</p>
                                                ) : accessInstructionsByBookingId[booking.id] ? (
                                                    <p>{accessInstructionsByBookingId[booking.id]}</p>
                                                ) : (
                                                    <p>The supplier has not added access instructions yet.</p>
                                                )}
                                            </div>
                                            )}
                                        </div>
                                        {booking.status === 'COMPLETED' &&
                                            expandedReviewBookingId === booking.id && (
                                            <div className="account-reviews-panel">
                                                <ReviewGroup
                                                    heading="Review of the listing"
                                                    reviews={reviewsAboutListing(
                                                        reviewsByBookingId[booking.id] ?? [],
                                                        booking)}
                                                    callerId={session.user.id}
                                                />
                                                <ReviewGroup
                                                    heading="Review of the customer"
                                                    reviews={reviewsAboutCustomer(
                                                        reviewsByBookingId[booking.id] ?? [],
                                                        booking)}
                                                    callerId={session.user.id}
                                                />
                                                {booking.reviewedByCaller ? (
                                                    <p className="account-reviews-empty">
                                                        You already reviewed this booking.
                                                    </p>
                                                ) : (
                                                    <form
                                                        aria-label={`Review booking ${booking.id}`}
                                                        onSubmit={(event) =>
                                                            handleAddReview(event, booking.id)}
                                                    >
                                                        <label className="auth-field">
                                                            <span>Rating</span>
                                                            <select name="rating"
                                                                value={(reviewFormByBookingId[booking.id] ??
                                                                    emptyReviewForm).rating}
                                                                onChange={(event) =>
                                                                    handleReviewFormChange(event, booking.id)}>
                                                                {[5, 4, 3, 2, 1].map((value) => (
                                                                    <option key={value} value={value}>
                                                                        {value}
                                                                    </option>
                                                                ))}
                                                            </select>
                                                        </label>
                                                        <label className="auth-field">
                                                            <span>Comment (optional)</span>
                                                            <input name="comment" type="text" maxLength={1000}
                                                                value={(reviewFormByBookingId[booking.id] ??
                                                                    emptyReviewForm).comment}
                                                                onChange={(event) =>
                                                                    handleReviewFormChange(event, booking.id)}/>
                                                        </label>
                                                        <button className="booking-link" type="submit"
                                                            disabled={workingReviewBookingId === booking.id}>
                                                            {workingReviewBookingId === booking.id
                                                                ? 'Submitting…'
                                                                : 'Leave a review'}
                                                        </button>
                                                    </form>
                                                )}
                                                {reviewError && (
                                                    <p className="booking-validation" role="alert">
                                                        {reviewError}
                                                    </p>
                                                )}
                                            </div>
                                        )}
                                        </div>
                                    </article>
                                ))}
                            </div>
                        )}
                        {bookingActionError && (
                            <p className="booking-validation" role="alert">
                                {bookingActionError}
                            </p>
                        )}
                    </section>
                </>
            )}
        </main>
    )
}

export default AccountPage
