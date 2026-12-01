import {useEffect, useState} from 'react'
import {
    deleteListingPhoto,
    listListingPhotos,
    uploadListingPhoto,
} from './listingPhotosDataSource'

function ListingPhotoManager({listingId, listingTitle}) {
    const [photos, setPhotos] = useState([])
    const [error, setError] = useState('')
    const [isLoading, setIsLoading] = useState(true)
    const [isWorking, setIsWorking] = useState(false)

    useEffect(() => {
        let isCurrent = true
        listListingPhotos(listingId)
            .then((result) => {
                if (isCurrent) setPhotos(result)
            })
            .catch((requestError) => {
                if (isCurrent) setError(requestError.message)
            })
            .finally(() => {
                if (isCurrent) setIsLoading(false)
            })

        return () => {
            isCurrent = false
        }
    }, [listingId])

    async function handleUpload(event) {
        const files = Array.from(event.currentTarget.files ?? [])
        event.currentTarget.value = ''
        if (files.length === 0) return

        setError('')
        setIsWorking(true)
        try {
            for (const file of files) {
                await uploadListingPhoto(listingId, file)
            }
            setPhotos(await listListingPhotos(listingId))
        } catch (uploadError) {
            setError(uploadError.message)
            try {
                setPhotos(await listListingPhotos(listingId))
            } catch {
                // Preserve the upload error if refreshing the gallery also fails.
            }
        } finally {
            setIsWorking(false)
        }
    }

    async function handleDelete(photoId) {
        setError('')
        setIsWorking(true)
        try {
            await deleteListingPhoto(listingId, photoId)
            setPhotos((current) => current.filter((photo) => photo.id !== photoId))
        } catch (deleteError) {
            setError(deleteError.message)
        } finally {
            setIsWorking(false)
        }
    }

    return (
        <section className="listing-photo-manager" aria-label={`Photos for ${listingTitle}`}>
            <h4>Listing photos ({photos.length}/5)</h4>
            {isLoading ? (
                <p role="status">Loading photos…</p>
            ) : (
                <>
                    {photos.length > 0 && (
                        <div className="listing-photo-manager-grid">
                            {photos.map((photo) => (
                                <div className="listing-photo-manager-item" key={photo.id}>
                                    <img src={photo.url} alt={listingTitle}/>
                                    <button
                                        className="account-action-button danger"
                                        type="button"
                                        disabled={isWorking}
                                        onClick={() => handleDelete(photo.id)}
                                    >
                                        Remove
                                    </button>
                                </div>
                            ))}
                        </div>
                    )}
                    {photos.length < 5 && (
                        <label className="auth-field listing-photo-upload">
                            <span>Add JPEG or PNG photos (5 MB max each)</span>
                            <input
                                type="file"
                                accept="image/jpeg,image/png"
                                multiple
                                disabled={isWorking}
                                onChange={handleUpload}
                            />
                        </label>
                    )}
                </>
            )}
            {error && <p className="booking-validation" role="alert">{error}</p>}
        </section>
    )
}

export default ListingPhotoManager
