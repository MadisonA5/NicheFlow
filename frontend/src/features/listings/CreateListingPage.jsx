import {useState} from 'react'
import {Link} from 'react-router-dom'
import {getSession} from '../auth/authDataSource'
import {createListing} from './createListingDataSource'
import ListingPhotoManager from './ListingPhotoManager'
import {uploadListingPhoto} from './listingPhotosDataSource'

const maxPhotoCount = 5
const maxPhotoSize = 5 * 1024 * 1024
const browserTimeZone = Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'

const initialForm = {
    title: '',
    category: '',
    price: '',
    location: '',
    description: '',
    accessInstructions: '',
    timeZone: browserTimeZone,
}

function CreateListingPage() {
    const session = getSession()
    const [form, setForm] = useState(initialForm)
    const [message, setMessage] = useState('')
    const [createdListing, setCreatedListing] = useState(null)
    const [isSubmitting, setIsSubmitting] = useState(false)
    const [selectedPhotos, setSelectedPhotos] = useState([])

    async function handleSubmit(event) {
        event.preventDefault()
        setMessage('')
        setIsSubmitting(true)

        try {
            const listing = await createListing(form)
            const failedPhotos = []
            for (const photo of selectedPhotos) {
                try {
                    await uploadListingPhoto(listing.id, photo)
                } catch {
                    failedPhotos.push(photo.name)
                }
            }
            setCreatedListing(listing)
            if (failedPhotos.length > 0) {
                setMessage(
                    `${failedPhotos.length} photo${failedPhotos.length === 1 ? '' : 's'} could not be uploaded. You can try again below.`,
                )
            }
        } catch (error) {
            setMessage(error.message)
        } finally {
            setIsSubmitting(false)
        }
    }

    function handleChange(event) {
        const {name, value} = event.target
        setForm((current) => ({...current, [name]: value}))
        setMessage('')
    }

    function handlePhotoChange(event) {
        const photos = Array.from(event.currentTarget.files ?? [])
        event.currentTarget.value = ''

        if (photos.length > maxPhotoCount) {
            setSelectedPhotos([])
            setMessage(`Choose no more than ${maxPhotoCount} photos.`)
            return
        }
        if (photos.some((photo) =>
            !['image/jpeg', 'image/png'].includes(photo.type))) {
            setSelectedPhotos([])
            setMessage('Photos must be JPEG or PNG images.')
            return
        }
        if (photos.some((photo) => photo.size > maxPhotoSize)) {
            setSelectedPhotos([])
            setMessage('Each photo must be 5 MB or smaller.')
            return
        }

        setSelectedPhotos(photos)
        setMessage('')
    }

    if (!session) {
        return (
            <main className="listing-page-message">
                <p role="status">Sign in with a supplier account to create a listing.</p>
                <Link className="text-link" to="/sign-in">Sign in</Link>
            </main>
        )
    }

    if (session.user.role !== 'SUPPLIER') {
        return (
            <main className="listing-page-message">
                <p role="alert">Only supplier accounts can create listings.</p>
                <Link className="text-link" to="/">Back to explore</Link>
            </main>
        )
    }

    return (
        <main className="auth-page">
            <header className="auth-header">
                <Link className="auth-back-link" to="/">← Back to explore</Link>
            </header>
            <section className="auth-main">
                <div className="auth-card create-listing-card">
                    <p className="eyebrow">Share something local</p>
                    <h1 id="create-listing-heading">Create a listing</h1>
                    <p className="auth-description">
                        Add the details customers need to discover your offering.
                    </p>

                    {createdListing ? (
                        <div className="create-listing-success" role="status">
                            <h2>Listing created</h2>
                            <p><strong>{createdListing.title}</strong> is now active.</p>
                            <p>Listing ID: {createdListing.id}</p>
                            <ListingPhotoManager
                                listingId={createdListing.id}
                                listingTitle={createdListing.title}
                            />
                            <Link className="booking-link" to="/">Back to explore</Link>
                        </div>
                    ) : (
                        <form
                            className="auth-form create-listing-form"
                            aria-labelledby="create-listing-heading"
                            onSubmit={handleSubmit}
                        >
                            <label className="auth-field">
                                <span>Listing title</span>
                                <input
                                    name="title"
                                    value={form.title}
                                    onChange={handleChange}
                                    maxLength={255}
                                    required
                                />
                            </label>
                            <label className="auth-field">
                                <span>Category</span>
                                <select
                                    name="category"
                                    value={form.category}
                                    onChange={handleChange}
                                    required
                                >
                                    <option value="">Choose a category</option>
                                    <option value="Workspace">Workspace</option>
                                    <option value="Outdoor">Outdoor</option>
                                    <option value="Events">Events</option>
                                    <option value="Services">Services</option>
                                    <option value="Other">Other</option>
                                </select>
                            </label>
                            <label className="auth-field">
                                <span>Price per hour ($)</span>
                                <input
                                    name="price"
                                    type="number"
                                    min="0"
                                    max="99999999.99"
                                    step="0.01"
                                    value={form.price}
                                    onChange={handleChange}
                                    required
                                />
                            </label>
                            <label className="auth-field">
                                <span>Listing time zone</span>
                                <input
                                    name="timeZone"
                                    value={form.timeZone}
                                    onChange={handleChange}
                                    maxLength={64}
                                    required
                                />
                                <small>Enter an IANA zone, such as America/Edmonton.</small>
                            </label>
                            <label className="auth-field">
                                <span>Location</span>
                                <input
                                    name="location"
                                    value={form.location}
                                    onChange={handleChange}
                                    maxLength={255}
                                    placeholder="City, province"
                                    required
                                />
                            </label>
                            <label className="auth-field">
                                <span>Description</span>
                                <textarea
                                    name="description"
                                    value={form.description}
                                    onChange={handleChange}
                                    maxLength={2000}
                                    rows={5}
                                    required
                                />
                            </label>
                            <label className="auth-field">
                                <span>Access instructions for booked customers (optional)</span>
                                <textarea
                                    name="accessInstructions"
                                    value={form.accessInstructions}
                                    onChange={handleChange}
                                    maxLength={1000}
                                    rows={4}
                                    aria-describedby="access-instructions-help"
                                />
                                <small id="access-instructions-help">
                                    Only the customer on a confirmed or completed booking can view these.
                                </small>
                            </label>
                            <label className="auth-field listing-photo-upload">
                                <span>Listing photos (optional, up to 5)</span>
                                <input
                                    type="file"
                                    accept="image/jpeg,image/png"
                                    multiple
                                    disabled={isSubmitting}
                                    onChange={handlePhotoChange}
                                    aria-describedby="listing-photos-help"
                                />
                                <small id="listing-photos-help">
                                    JPEG or PNG, up to 5 MB each. Photos are uploaded with your listing.
                                </small>
                            </label>
                            {selectedPhotos.length > 0 && (
                                <p role="status">
                                    {selectedPhotos.length} photo{selectedPhotos.length === 1 ? '' : 's'} selected
                                </p>
                            )}
                            <button
                                className="auth-submit-button"
                                type="submit"
                                disabled={isSubmitting}
                            >
                                {isSubmitting
                                    ? selectedPhotos.length > 0
                                        ? 'Creating listing and uploading photos…'
                                        : 'Creating…'
                                    : 'Create listing'}
                            </button>
                        </form>
                    )}
                    {message && <p className="booking-validation" role="alert">{message}</p>}
                </div>
            </section>
        </main>
    )
}

export default CreateListingPage
