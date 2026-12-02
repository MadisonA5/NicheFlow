import {getSession, rejectIfUnauthorized} from '../auth/authDataSource'

function adminSession() {
    const session = getSession()
    if (!session?.token || session.user.role !== 'ADMIN') {
        throw new Error('Sign in with an admin account to manage NicheFlow.')
    }
    return session
}

async function adminRequest(path, options = {}) {
    const session = adminSession()
    const response = await fetch(path, {
        ...options,
        headers: {
            Authorization: `Bearer ${session.token}`,
            ...options.headers,
        },
    })
    const payload = await response.json().catch(() => null)

    rejectIfUnauthorized(response)
    if (!response.ok) {
        throw new Error(
            payload?.detail ?? `Admin request failed (${response.status}).`,
        )
    }
    return payload
}

function pageQuery(page) {
    return `page=${Number(page)}&size=20`
}

function isPage(payload, hasItem) {
    return Array.isArray(payload?.items) &&
        payload.items.every(hasItem) &&
        Number.isInteger(payload.page) &&
        Number.isInteger(payload.size) &&
        Number.isFinite(payload.totalElements) &&
        Number.isInteger(payload.totalPages)
}

export async function listAdminUsers(page = 0) {
    const payload = await adminRequest(`/api/admin/users?${pageQuery(page)}`)
    if (!isPage(payload, (user) => Number.isInteger(Number(user?.id)) &&
        typeof user?.name === 'string' && typeof user?.email === 'string' &&
        typeof user?.role === 'string')) {
        throw new Error('The admin account response was not in the expected format.')
    }
    return payload
}

export async function listAdminBookings(page = 0) {
    const payload = await adminRequest(`/api/admin/bookings?${pageQuery(page)}`)
    if (!isPage(payload, (booking) => Number.isInteger(Number(booking?.id)) &&
        Number.isInteger(Number(booking?.listingId)) &&
        Number.isInteger(Number(booking?.customerId)) &&
        typeof booking?.status === 'string')) {
        throw new Error('The admin booking response was not in the expected format.')
    }
    return payload
}

export async function cancelAdminBooking(bookingId) {
    const payload = await adminRequest(`/api/bookings/${Number(bookingId)}/cancel`, {
        method: 'PUT',
    })
    if (Number(payload?.id) !== Number(bookingId) ||
        payload?.status !== 'CANCELLED') {
        throw new Error('The cancellation response was not in the expected format.')
    }
    return payload
}

export function deleteAdminUser(userId) {
    return adminRequest(`/api/admin/users/${Number(userId)}`, {
        method: 'DELETE',
    })
}
