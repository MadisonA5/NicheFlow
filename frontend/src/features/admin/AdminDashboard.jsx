import {useEffect, useState} from 'react'
import {Link, Navigate} from 'react-router-dom'
import {getSession} from '../auth/authDataSource'
import {
    cancelAdminBooking,
    deleteAdminUser,
    listAdminBookings,
    listAdminUsers,
} from './adminDataSource'
import './AdminDashboard.css'

function formatDate(value) {
    return value ? new Date(value).toLocaleString() : '—'
}

function PageControls({page, totalPages, onChange, label}) {
    if (totalPages <= 1) return null

    return (
        <nav className="admin-pagination" aria-label={label}>
            <button type="button" disabled={page === 0} onClick={() => onChange(page - 1)}>
                Previous
            </button>
            <span>Page {page + 1} of {totalPages}</span>
            <button
                type="button"
                disabled={page + 1 >= totalPages}
                onClick={() => onChange(page + 1)}
            >
                Next
            </button>
        </nav>
    )
}

function AdminDashboard() {
    const session = getSession()
    const [section, setSection] = useState('users')
    const [users, setUsers] = useState(null)
    const [bookings, setBookings] = useState(null)
    const [userPage, setUserPage] = useState(0)
    const [bookingPage, setBookingPage] = useState(0)
    const [refreshKey, setRefreshKey] = useState(0)
    const [isLoading, setIsLoading] = useState(true)
    const [loadError, setLoadError] = useState('')
    const [actionError, setActionError] = useState('')

    useEffect(() => {
        let isCurrent = true
        setIsLoading(true)
        setLoadError('')
        const request = section === 'users'
            ? listAdminUsers(userPage)
            : listAdminBookings(bookingPage)

        request.then((result) => {
            if (!isCurrent) return
            if (section === 'users') setUsers(result)
            else setBookings(result)
        }).catch((error) => {
            if (isCurrent) setLoadError(error.message)
        }).finally(() => {
            if (isCurrent) setIsLoading(false)
        })

        return () => {
            isCurrent = false
        }
    }, [section, userPage, bookingPage, refreshKey])

    if (!session) return <Navigate to="/sign-in" replace/>
    if (session.user.role !== 'ADMIN') return <Navigate to="/" replace/>

    async function removeUser(user) {
        if (!window.confirm(
            `Delete ${user.name} (${user.email})? Their account will be anonymized, supplier listings deactivated, and booking history retained.`,
        )) return

        setActionError('')
        try {
            await deleteAdminUser(user.id)
            if (users?.items.length === 1 && userPage > 0) {
                setUserPage(userPage - 1)
            } else {
                setRefreshKey((key) => key + 1)
            }
        } catch (error) {
            setActionError(error.message)
        }
    }

    async function cancelBooking(booking) {
        if (!window.confirm(
            `Cancel booking ${booking.id}? The applicable refund will be calculated and recorded.`,
        )) return

        setActionError('')
        try {
            await cancelAdminBooking(booking.id)
            setRefreshKey((key) => key + 1)
        } catch (error) {
            setActionError(error.message)
        }
    }

    return (
        <main className="admin-dashboard">
            <header className="admin-heading">
                <div>
                    <p className="eyebrow">NicheFlow administration</p>
                    <h1>Admin dashboard</h1>
                    <p>Review accounts and bookings, and take careful action when needed.</p>
                </div>
                <Link className="text-link" to="/">Back to marketplace</Link>
            </header>

            <nav className="admin-tabs" aria-label="Admin sections">
                <button
                    type="button"
                    aria-current={section === 'users' ? 'page' : undefined}
                    onClick={() => setSection('users')}
                >
                    Accounts
                </button>
                <button
                    type="button"
                    aria-current={section === 'bookings' ? 'page' : undefined}
                    onClick={() => setSection('bookings')}
                >
                    Bookings
                </button>
            </nav>

            {actionError && <p className="admin-error" role="alert">{actionError}</p>}
            {isLoading ? (
                <p className="admin-empty" role="status">Loading {section}…</p>
            ) : loadError ? (
                <p className="admin-error" role="alert">{loadError}</p>
            ) : section === 'users' ? (
                <section aria-labelledby="admin-accounts-heading">
                    <div className="admin-section-heading">
                        <div>
                            <h2 id="admin-accounts-heading">Accounts</h2>
                            <p>{users?.totalElements ?? 0} active accounts</p>
                        </div>
                    </div>
                    {users?.items.length ? (
                        <div className="admin-table-wrap">
                            <table className="admin-table">
                                <thead>
                                    <tr><th>ID</th><th>Name</th><th>Email</th><th>Role</th><th>Action</th></tr>
                                </thead>
                                <tbody>
                                    {users.items.map((user) => (
                                        <tr key={user.id}>
                                            <td>{user.id}</td>
                                            <td>{user.name}</td>
                                            <td>{user.email}</td>
                                            <td>{user.role}</td>
                                            <td>
                                                {user.role === 'ADMIN' ? (
                                                    <span>Protected</span>
                                                ) : (
                                                    <button
                                                        className="admin-danger-button"
                                                        type="button"
                                                        aria-label={`Delete account for ${user.email}`}
                                                        onClick={() => removeUser(user)}
                                                    >
                                                        Delete account
                                                    </button>
                                                )}
                                            </td>
                                        </tr>
                                    ))}
                                </tbody>
                            </table>
                        </div>
                    ) : (
                        <p className="admin-empty" role="status">No active accounts found.</p>
                    )}
                    <PageControls
                        page={userPage}
                        totalPages={users?.totalPages ?? 0}
                        onChange={setUserPage}
                        label="Account pages"
                    />
                </section>
            ) : (
                <section aria-labelledby="admin-bookings-heading">
                    <div className="admin-section-heading">
                        <div>
                            <h2 id="admin-bookings-heading">Bookings</h2>
                            <p>{bookings?.totalElements ?? 0} bookings</p>
                        </div>
                    </div>
                    {bookings?.items.length ? (
                        <div className="admin-table-wrap">
                            <table className="admin-table">
                                <thead>
                                    <tr>
                                        <th>ID</th><th>Listing</th><th>Customer</th>
                                        <th>Schedule</th><th>Status</th><th>Refund</th><th>Action</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    {bookings.items.map((booking) => (
                                        <tr key={booking.id}>
                                            <td>{booking.id}</td>
                                            <td>{booking.listingId}</td>
                                            <td>{booking.customerId}</td>
                                            <td>{formatDate(booking.startTime)} – {formatDate(booking.endTime)}</td>
                                            <td>{booking.status}</td>
                                            <td>{booking.refundAmount ?? '—'}</td>
                                            <td>
                                                {['PENDING', 'ACCEPTED', 'CONFIRMED'].includes(booking.status) ? (
                                                    <button
                                                        className="admin-danger-button"
                                                        type="button"
                                                        aria-label={`Cancel booking ${booking.id}`}
                                                        onClick={() => cancelBooking(booking)}
                                                    >
                                                        Cancel booking
                                                    </button>
                                                ) : '—'}
                                            </td>
                                        </tr>
                                    ))}
                                </tbody>
                            </table>
                        </div>
                    ) : (
                        <p className="admin-empty" role="status">No bookings found.</p>
                    )}
                    <PageControls
                        page={bookingPage}
                        totalPages={bookings?.totalPages ?? 0}
                        onChange={setBookingPage}
                        label="Booking pages"
                    />
                </section>
            )}
        </main>
    )
}

export default AdminDashboard
