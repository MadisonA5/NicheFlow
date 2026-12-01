import {getSession, rejectIfUnauthorized} from '../auth/authDataSource'

async function readPayload(response, authenticated = false) {
    const payload = await response.json().catch(() => null)
    if (authenticated) {
        rejectIfUnauthorized(response)
    }
    if (!response.ok) {
        throw new Error(payload?.detail ?? `Photo request failed (${response.status}).`)
    }
    return payload
}

export async function listListingPhotos(listingId) {
    const response = await fetch(`/api/listings/${listingId}/photos`)
    const payload = await readPayload(response)
    if (!Array.isArray(payload)
        || payload.some((photo) => !photo?.id || !photo?.url)) {
        throw new Error('The listing photo response was not in the expected format.')
    }
    return payload
}

export async function uploadListingPhoto(listingId, file) {
    const session = getSession()
    if (!session?.token || session.user.role !== 'SUPPLIER') {
        throw new Error('Sign in with a supplier account to upload listing photos.')
    }

    const formData = new FormData()
    formData.append('photo', file)
    const response = await fetch(`/api/listings/${listingId}/photos`, {
        method: 'POST',
        headers: {Authorization: 'Bearer ' + session.token},
        body: formData,
    })
    const payload = await readPayload(response, true)
    if (!payload?.id || !payload?.url) {
        throw new Error('The listing photo response was not in the expected format.')
    }
    return payload
}

export async function deleteListingPhoto(listingId, photoId) {
    const session = getSession()
    if (!session?.token || session.user.role !== 'SUPPLIER') {
        throw new Error('Sign in with a supplier account to remove listing photos.')
    }

    const response = await fetch(
        `/api/listings/${listingId}/photos/${photoId}`,
        {
            method: 'DELETE',
            headers: {Authorization: 'Bearer ' + session.token},
        },
    )
    await readPayload(response, true)
}
