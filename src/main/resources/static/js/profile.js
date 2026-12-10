
let currentProfileUser = null;
let myProfilePosts = [];
let editingPostId = null;
let deletingPostId = null;


// LOAD PROFILE
async function loadProfile() {
    const usernameElement = document.getElementById('profileUsername');
    const bioElement = document.getElementById('profileBio');
    const avatarElement = document.getElementById('profileAvatar');
    const gallery = document.getElementById('myPostsGallery');
    const postCount = document.getElementById('postCount');

    try {
        const userResponse = await fetch('/api/users/me', {
            credentials: 'include'
        });

        if (!userResponse.ok) {
            window.location.href = '/login.html';
            return;
        }

        currentProfileUser = await userResponse.json();

        const username = currentProfileUser.username || 'User';

        usernameElement.textContent = username;
        avatarElement.textContent = username.charAt(0).toUpperCase();
        bioElement.textContent =
            currentProfileUser.bio || 'Welcome to my profile!';

        const postsResponse = await fetch('/api/posts', {
            credentials: 'include'
        });

        if (!postsResponse.ok) {
            throw new Error('Could not load posts');
        }

        const allPosts = await postsResponse.json();

        myProfilePosts = allPosts.filter(post => {
            const postUserId = post.user?.id ?? post.userId;
            return String(postUserId) === String(currentProfileUser.id);
        });

        postCount.textContent = myProfilePosts.length;

        if (myProfilePosts.length === 0) {
            gallery.innerHTML = `
                <p style="color:#777;grid-column:1/-1;">
                    You haven't shared any posts yet.
                </p>
            `;
            return;
        }

        gallery.innerHTML = myProfilePosts.map(post => {
            const content = post.content || '';
            const urlMatch = content.match(/https?:\/\/[^\s"'<>]+/i);

            const imageUrl =
                post.imageUrl ||
                post.photoUrl ||
                post.mediaUrl ||
                post.image ||
                post.url ||
                (urlMatch ? urlMatch[0] : '');

            const caption = urlMatch
                ? content.replace(urlMatch[0], '').trim()
                : content;

            return `
                <div class="gallery-item">

                    ${imageUrl ? `
                        <img
                            src="${escapeProfileText(imageUrl)}"
                            alt="My post"
                            onerror="this.style.display='none'"
                        >
                    ` : ''}

                    ${caption ? `
                        <p class="gallery-caption">
                            ${escapeProfileText(caption)}
                        </p>
                    ` : ''}

                    <div class="gallery-actions">
                        <button type="button"
                            onclick="editProfilePost(${post.id})">
                            Edit
                        </button>

                        <button type="button"
                            onclick="deleteProfilePost(${post.id})">
                            Delete
                        </button>
                    </div>

                </div>
            `;
        }).join('');

    } catch (error) {
        console.error('Profile loading error:', error);

        usernameElement.textContent = 'Unable to load profile';

        gallery.innerHTML = `
            <p style="color:#777;grid-column:1/-1;">
                Could not load your profile. Please try again.
            </p>
        `;
    }
}


// ESCAPE TEXT
function escapeProfileText(value) {
    return String(value ?? '').replace(/[&<>"']/g, char => ({
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
    })[char]);
}


// CREATE POST
async function createPost() {
    const imageUrl = document.getElementById('postImageUrl').value.trim();
    const caption = document.getElementById('postContent').value.trim();
    const status = document.getElementById('postStatus');

    if (!caption) {
        status.textContent = 'Please enter a caption.';
        status.style.color = 'red';
        return;
    }

    const content = imageUrl
        ? `${caption}\n${imageUrl}`
        : caption;

    try {
        const response = await fetch('/api/posts', {
            method: 'POST',
            credentials: 'include',
            headers: {
                'Content-Type': 'application/json'
            },
            body: JSON.stringify({ content })
        });

        if (response.ok) {
            document.getElementById('postContent').value = '';
            document.getElementById('postImageUrl').value = '';

            status.textContent = 'Post shared successfully!';
            status.style.color = 'green';

            await loadProfile();
        } else {
            const errorText = await response.text();
            status.textContent = errorText || 'Could not publish post.';
            status.style.color = 'red';
        }

    } catch (error) {
        console.error('Post creation error:', error);
        status.textContent = 'Unable to connect to the server.';
        status.style.color = 'red';
    }
}


// EDIT POST - OPEN EXISTING MODAL
function editProfilePost(postId) {
    const post = myProfilePosts.find(
        p => String(p.id) === String(postId)
    );

    if (!post) {
        alert('Post not found.');
        return;
    }

    editingPostId = postId;

    const content = post.content || '';
    const urlMatch = content.match(/https?:\/\/[^\s"'<>]+/i);

    const imageUrl =
        post.imageUrl ||
        post.photoUrl ||
        post.mediaUrl ||
        post.image ||
        post.url ||
        (urlMatch ? urlMatch[0] : '');

    const caption = urlMatch
        ? content.replace(urlMatch[0], '').trim()
        : content;

    document.getElementById('editPostCaption').value = caption;
    document.getElementById('editPostImage').value = imageUrl;

    document.getElementById('editPostModal')
        .classList.add('active');
}


// CLOSE EDIT POST MODAL
function closeEditPostModal() {
    document.getElementById('editPostModal')
        .classList.remove('active');

    editingPostId = null;
}


// SAVE EDITED POST
async function saveProfilePostEdit() {
    if (editingPostId === null) {
        return;
    }

    const caption = document.getElementById('editPostCaption').value.trim();
    const imageUrl = document.getElementById('editPostImage').value.trim();

    if (!caption) {
        alert('Please enter a caption.');
        return;
    }

    const content = imageUrl
        ? `${caption}\n${imageUrl}`
        : caption;

    try {
        const response = await fetch(`/api/posts/${editingPostId}`, {
            method: 'PUT',
            credentials: 'include',
            headers: {
                'Content-Type': 'application/json'
            },
            body: JSON.stringify({ content })
        });

        if (response.ok) {
            closeEditPostModal();
            await loadProfile();
        } else {
            const errorText = await response.text();
            alert(errorText || 'Unable to update post.');
        }

    } catch (error) {
        console.error('Edit post error:', error);
        alert('Unable to connect to the server.');
    }
}


// DELETE POST - OPEN CUSTOM MODAL
function deleteProfilePost(postId) {
    deletingPostId = postId;

    document.getElementById('deletePostModal')
        .classList.add('active');
}


// CLOSE DELETE MODAL
function closeDeletePostModal() {
    document.getElementById('deletePostModal')
        .classList.remove('active');

    deletingPostId = null;
}


// CONFIRM DELETE
async function confirmProfilePostDelete() {
    if (deletingPostId === null) return;

    try {
        const response = await fetch(
            `/api/posts/${deletingPostId}`,
            {
                method: 'DELETE',
                credentials: 'include'
            }
        );

        if (response.ok) {
            closeDeletePostModal();
            await loadProfile();
        } else {
            const errorText = await response.text();
            alert(errorText || 'Unable to delete post.');
        }

    } catch (error) {
        console.error('Delete post error:', error);
        alert('Unable to connect to the server.');
    }
}


// EDIT PROFILE
function editProfile() {
    if (!currentProfileUser) return;
    document.getElementById('editProfileUsername').value = currentProfileUser.username || '';
    document.getElementById('editProfileBio').value = currentProfileUser.bio || '';
    document.getElementById('editProfileModal').classList.add('active');
}

function closeEditProfileModal() {
    document.getElementById('editProfileModal').classList.remove('active');
}

async function saveProfileDetails() {
    const username = document.getElementById('editProfileUsername').value.trim();
    const bio = document.getElementById('editProfileBio').value.trim();
    if (!username) return alert('Username cannot be empty.');
    try {
        const response = await fetch('/api/users/me', {
            method: 'PUT', credentials: 'include',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ username, bio })
        });
        if (!response.ok) return alert(await response.text() || 'Could not update profile.');
        currentProfileUser = await response.json();
        closeEditProfileModal();
        await loadProfile();
    } catch (error) {
        console.error('Profile update error:', error);
        alert('Unable to connect to the server.');
    }
}

function openDeleteAccountModal() {
    document.getElementById('deleteAccountPassword').value = '';
    document.getElementById('deleteAccountModal').classList.add('active');
}

function closeDeleteAccountModal() {
    document.getElementById('deleteAccountModal').classList.remove('active');
}

async function confirmDeleteAccount() {
    const password = document.getElementById('deleteAccountPassword').value;
    if (!password) return alert('Enter your password to confirm.');
    const confirmation = confirm('Are you absolutely sure? Your account and all associated data will be permanently deleted.');
    if (!confirmation) return;
    try {
        const response = await fetch('/api/users/me', {
            method: 'DELETE', credentials: 'include',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ password })
        });
        if (!response.ok) return alert(await response.text() || 'Account deletion failed.');
        window.location.href = '/signup.html';
    } catch (error) {
        console.error('Account deletion error:', error);
        alert('Unable to connect to the server.');
    }
}


// INITIAL LOAD
loadProfile();
