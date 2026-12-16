package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.UUID

class MessagingRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun syncCurrentUserProfile_createsPrivateAndPublicDocs_andAllowsOwnerRead() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val user = checkNotNull(auth.currentUser)
        val repo = MessagingRepository(firestore, auth)

        val syncResult = withTimeout(DEFAULT_TIMEOUT_MS) { repo.syncCurrentUserProfile(user) }
        assertTrue("Sync failed: ${syncResult.exceptionOrNull()}", syncResult.isSuccess)

        val privateUser = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observePrivateUser(uid).first { it != null }
        }
        assertNotNull(privateUser)
        assertEquals(uid, privateUser?.userId)

        val publicProfile = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeUserProfile(uid).first { it != null }
        }
        assertNotNull(publicProfile)
        assertTrue(publicProfile?.isDiscoverable == true)
    }

    @Test
    fun observePrivateUser_crossUserAccess_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val aliceUser = checkNotNull(auth.currentUser)
        val aliceRepo = MessagingRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) { aliceRepo.syncCurrentUserProfile(aliceUser).getOrThrow() }

        signInTestUser(BOB_EMAIL)
        val bobRepo = MessagingRepository(firestore, auth)
        try {
            withTimeout(FLOW_TIMEOUT_MS) { bobRepo.observePrivateUser(aliceUid).first() }
            fail("Expected PERMISSION_DENIED when reading another user's private doc")
        } catch (e: Exception) {
            val firestoreException = checkNotNull(e.unwrapFirestoreException()) {
                "Expected FirebaseFirestoreException, got $e"
            }
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreException.code)
        }
    }

    @Test
    fun directChatAndMessaging_endToEndFlow_worksForParticipantsAndDeniesOutsiders() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val aliceRepo = MessagingRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.syncCurrentUserProfile(checkNotNull(auth.currentUser)).getOrThrow()
        }
        val aliceProfile = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeUserProfile(aliceUid).first { it != null }!!
        }

        val bobUid = signInTestUser(BOB_EMAIL)
        val bobRepo = MessagingRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.syncCurrentUserProfile(checkNotNull(auth.currentUser)).getOrThrow()
        }
        val bobProfile = withTimeout(FLOW_TIMEOUT_MS) {
            bobRepo.observeUserProfile(bobUid).first { it != null }!!
        }

        // Alice starts a DM with Bob
        signInTestUser(ALICE_EMAIL)
        val convId = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.getOrCreateDirectConversation(aliceProfile, bobProfile).getOrThrow()
        }
        val conv = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeConversation(convId).first { it != null }!!
        }

        // Alice sends a text message
        val uniqueText = "Hey Bob ${UUID.randomUUID()}"
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.sendTextMessage(conv, aliceProfile, uniqueText).getOrThrow()
        }

        // Bob observes the message in real time and reacts
        signInTestUser(BOB_EMAIL)
        val bobMessages = withTimeout(FLOW_TIMEOUT_MS) {
            bobRepo.observeMessages(convId, bobUid).first { list -> list.any { it.text == uniqueText } }
        }
        val targetMsg = bobMessages.first { it.text == uniqueText }
        withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.toggleReaction(convId, targetMsg, "🔥").getOrThrow()
        }

        // Charlie (outsider) sees zero messages on his own filtered query and gets PERMISSION_DENIED on Alice's query or direct doc read
        val charlieUid = signInTestUser(CHARLIE_EMAIL)
        val charlieRepo = MessagingRepository(firestore, auth)
        val charlieVisible = withTimeout(FLOW_TIMEOUT_MS) {
            charlieRepo.observeMessages(convId, charlieUid).first()
        }
        assertTrue(charlieVisible.isEmpty())

        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                charlieRepo.observeMessages(convId, aliceUid).first()
            }
            fail("Expected PERMISSION_DENIED when Charlie queries Alice's messages")
        } catch (e: Exception) {
            val firestoreException = checkNotNull(e.unwrapFirestoreException()) {
                "Expected FirebaseFirestoreException, got $e"
            }
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreException.code)
        }

        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                charlieRepo.observeConversation(convId).first()
            }
            fail("Expected PERMISSION_DENIED when Charlie reads Alice & Bob's conversation")
        } catch (e: Exception) {
            val firestoreException = checkNotNull(e.unwrapFirestoreException()) {
                "Expected FirebaseFirestoreException, got $e"
            }
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreException.code)
        }
    }

    @Test
    fun groupChat_createPollAndVote_succeedsForParticipants() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val aliceRepo = MessagingRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.syncCurrentUserProfile(checkNotNull(auth.currentUser)).getOrThrow()
        }
        val aliceProfile = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeUserProfile(aliceUid).first { it != null }!!
        }

        val bobUid = signInTestUser(BOB_EMAIL)
        val bobRepo = MessagingRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.syncCurrentUserProfile(checkNotNull(auth.currentUser)).getOrThrow()
        }
        val bobProfile = withTimeout(FLOW_TIMEOUT_MS) {
            bobRepo.observeUserProfile(bobUid).first { it != null }!!
        }

        signInTestUser(ALICE_EMAIL)
        val groupId = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.createGroupConversation(
                title = "Weekend Trip ${UUID.randomUUID().toString().take(6)}",
                topic = "Planning",
                currentProfile = aliceProfile,
                selectedMembers = listOf(bobProfile)
            ).getOrThrow()
        }
        val groupConv = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeConversation(groupId).first { it != null }!!
        }

        val pollQuestion = "Where to eat?"
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.sendPollMessage(groupConv, aliceProfile, pollQuestion, listOf("Tacos", "Ramen")).getOrThrow()
        }

        signInTestUser(BOB_EMAIL)
        val messages = withTimeout(FLOW_TIMEOUT_MS) {
            bobRepo.observeMessages(groupId, bobUid).first { list -> list.any { it.pollQuestion == pollQuestion } }
        }
        val pollMsg = messages.first { it.pollQuestion == pollQuestion }
        withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.votePoll(groupId, pollMsg, 1).getOrThrow()
        }
        val updated = withTimeout(FLOW_TIMEOUT_MS) {
            bobRepo.observeMessages(groupId, bobUid).first { list ->
                list.any { it.id == pollMsg.id && it.pollVotes?.get(bobUid) == "1" }
            }
        }
        assertFalse(updated.isEmpty())
    }

    @Test
    fun removeOrDeleteConversation_deniesDirectDelete_andLeavesGroupWithSystemMessage() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val aliceRepo = MessagingRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.syncCurrentUserProfile(checkNotNull(auth.currentUser)).getOrThrow()
        }
        val aliceProfile = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeUserProfile(aliceUid).first { it != null }!!
        }

        val bobUid = signInTestUser(BOB_EMAIL)
        val bobRepo = MessagingRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.syncCurrentUserProfile(checkNotNull(auth.currentUser)).getOrThrow()
        }
        val bobProfile = withTimeout(FLOW_TIMEOUT_MS) {
            bobRepo.observeUserProfile(bobUid).first { it != null }!!
        }

        val charlieUid = signInTestUser(CHARLIE_EMAIL)
        val charlieRepo = MessagingRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            charlieRepo.syncCurrentUserProfile(checkNotNull(auth.currentUser)).getOrThrow()
        }
        val charlieProfile = withTimeout(FLOW_TIMEOUT_MS) {
            charlieRepo.observeUserProfile(charlieUid).first { it != null }!!
        }

        // Alice creates a DM and a group with Bob; Alice is initial admin
        signInTestUser(ALICE_EMAIL)
        val dmId = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.getOrCreateDirectConversation(aliceProfile, bobProfile).getOrThrow()
        }
        val groupId = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.createGroupConversation(
                title = "Swipe Group ${UUID.randomUUID().toString().take(6)}",
                topic = "Testing",
                currentProfile = aliceProfile,
                selectedMembers = listOf(bobProfile)
            ).getOrThrow()
        }
        val initialGroup = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeConversation(groupId).first { it != null }!!
        }
        assertEquals(listOf(aliceUid), initialGroup.admins)

        // Admin Alice adds Charlie -> writes "Alice added ..." system message
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.addGroupMembers(initialGroup, listOf(charlieProfile), aliceProfile).getOrThrow()
        }
        val afterAddMessages = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeMessages(groupId, aliceUid).first { list ->
                list.any { it.type == com.example.data.model.Message.TYPE_SYSTEM }
            }
        }
        assertTrue(afterAddMessages.any { it.text?.contains("added") == true })

        // Direct chat deletion from client fails; Bob leaving group succeeds and writes "left" system message
        signInTestUser(BOB_EMAIL)
        val bobDm = withTimeout(FLOW_TIMEOUT_MS) {
            bobRepo.observeConversation(dmId).first { it != null }!!
        }
        val bobGroup = withTimeout(FLOW_TIMEOUT_MS) {
            bobRepo.observeConversation(groupId).first { it != null && charlieUid in it.members.orEmpty() }!!
        }

        val dmOutcome = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.removeOrDeleteConversation(bobDm, bobProfile)
        }
        assertTrue("Expected direct chat deletion from client to fail", dmOutcome.isFailure)

        val groupOutcome = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.removeOrDeleteConversation(bobGroup, bobProfile).getOrThrow()
        }
        assertFalse("Expected Bob to leave group rather than delete it", groupOutcome)

        // Alice (last admin) sees Bob removed and "left" system message; Alice names Charlie as admin to leave
        signInTestUser(ALICE_EMAIL)
        val aliceGroup = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeConversation(groupId).first { it != null && bobUid !in it.members.orEmpty() }!!
        }
        assertFalse(bobUid in aliceGroup.members.orEmpty())
        val afterLeaveMessages = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeMessages(groupId, aliceUid).first { list ->
                list.any { it.type == com.example.data.model.Message.TYPE_SYSTEM && it.text?.contains("left") == true }
            }
        }
        assertTrue(afterLeaveMessages.isNotEmpty())

        val lastAdminNoNextResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.leaveGroup(aliceGroup, aliceProfile, nextAdminUserId = null)
        }
        assertTrue("Last admin cannot leave without naming another admin", lastAdminNoNextResult.isFailure)

        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.leaveGroup(aliceGroup, aliceProfile, nextAdminUserId = charlieUid).getOrThrow()
        }
        signInTestUser(CHARLIE_EMAIL)
        val charlieGroup = withTimeout(FLOW_TIMEOUT_MS) {
            charlieRepo.observeConversation(groupId).first { it != null && aliceUid !in it.members.orEmpty() }!!
        }
        assertEquals(listOf(charlieUid), charlieGroup.admins)
    }

    @Test
    fun socialMessagingOptions_voiceForwardPinMuteBlock_succeedAndPersist() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val aliceRepo = MessagingRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.syncCurrentUserProfile(checkNotNull(auth.currentUser)).getOrThrow()
        }
        val aliceProfile = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeUserProfile(aliceUid).first { it != null }!!
        }

        val bobUid = signInTestUser(BOB_EMAIL)
        val bobRepo = MessagingRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.syncCurrentUserProfile(checkNotNull(auth.currentUser)).getOrThrow()
        }
        val bobProfile = withTimeout(FLOW_TIMEOUT_MS) {
            bobRepo.observeUserProfile(bobUid).first { it != null }!!
        }

        val charlieUid = signInTestUser(CHARLIE_EMAIL)
        val charlieRepo = MessagingRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            charlieRepo.syncCurrentUserProfile(checkNotNull(auth.currentUser)).getOrThrow()
        }
        val charlieProfile = withTimeout(FLOW_TIMEOUT_MS) {
            charlieRepo.observeUserProfile(charlieUid).first { it != null }!!
        }

        signInTestUser(ALICE_EMAIL)
        val dmId = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.getOrCreateDirectConversation(aliceProfile, bobProfile).getOrThrow()
        }
        val forwardTargetId = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.getOrCreateDirectConversation(aliceProfile, charlieProfile).getOrThrow()
        }
        val dmConv = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeConversation(dmId).first { it != null }!!
        }
        val notesConv = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeConversation(forwardTargetId).first { it != null }!!
        }

        // Send a voice note into DM
        val fakeAudioBase64 = "UklGRiQAAABXQVZFZm10IBAAAAABAAEAQB8AAEAfAAABAAgAZGF0YQAAAAA="
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.sendVoiceMessage(dmConv, aliceProfile, fakeAudioBase64, 5).getOrThrow()
        }
        val dmMessages = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeMessages(dmId, aliceUid).first { list -> list.any { it.type == com.example.data.model.Message.TYPE_AUDIO } }
        }
        val voiceMsg = dmMessages.first { it.type == com.example.data.model.Message.TYPE_AUDIO }
        assertEquals(5, voiceMsg.audioDurationSec)

        // Forward that voice note to another direct conversation
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.forwardMessage(notesConv, aliceProfile, voiceMsg).getOrThrow()
        }
        val notesMessages = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeMessages(forwardTargetId, aliceUid).first { list -> list.any { it.isForwarded == true } }
        }
        assertTrue(notesMessages.any { it.isForwarded == true && it.type == com.example.data.model.Message.TYPE_AUDIO })

        // Pin message inside DM
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.pinMessage(dmId, voiceMsg).getOrThrow()
        }
        val pinnedConv = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeConversation(dmId).first { it?.pinnedMessageId == voiceMsg.id }!!
        }
        assertEquals(voiceMsg.id, pinnedConv.pinnedMessageId)

        // Pin & Mute conversation & Mark Unread
        withTimeout(DEFAULT_TIMEOUT_MS) {
            assertTrue(aliceRepo.togglePinConversation(pinnedConv).getOrThrow())
        }
        val afterPin = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeConversation(dmId).first { it?.isPinnedBy(aliceUid) == true }!!
        }
        withTimeout(DEFAULT_TIMEOUT_MS) {
            assertTrue(aliceRepo.toggleMuteConversation(afterPin).getOrThrow())
            assertTrue(aliceRepo.toggleMarkUnread(afterPin).getOrThrow())
        }
        val afterFlags = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeConversation(dmId).first {
                it != null && it.isMutedBy(aliceUid) && it.unreadCountFor(aliceUid) == 1L
            }!!
        }
        assertTrue(afterFlags.isMutedBy(aliceUid))
        assertTrue(afterFlags.isPinnedBy(aliceUid))

        // Block & Unblock Bob
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.setUserBlocked(bobUid, true).getOrThrow()
        }
        val blockedPrivate = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observePrivateUser(aliceUid).first { it != null && bobUid in it.blockedUserIds.orEmpty() }!!
        }
        assertTrue(bobUid in blockedPrivate.blockedUserIds.orEmpty())

        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.setUserBlocked(bobUid, false).getOrThrow()
        }
        val unblockedPrivate = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observePrivateUser(aliceUid).first { it != null && bobUid !in it.blockedUserIds.orEmpty() }!!
        }
        assertFalse(bobUid in unblockedPrivate.blockedUserIds.orEmpty())
    }

    @Test
    fun typingIndicator_setAndClearAndMessageSendAtomicallyClears_succeedsForParticipants() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val aliceRepo = MessagingRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.syncCurrentUserProfile(checkNotNull(auth.currentUser)).getOrThrow()
        }
        val aliceProfile = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeUserProfile(aliceUid).first { it != null }!!
        }

        val bobUid = signInTestUser(BOB_EMAIL)
        val bobRepo = MessagingRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.syncCurrentUserProfile(checkNotNull(auth.currentUser)).getOrThrow()
        }
        val bobProfile = withTimeout(FLOW_TIMEOUT_MS) {
            bobRepo.observeUserProfile(bobUid).first { it != null }!!
        }

        signInTestUser(ALICE_EMAIL)
        val dmId = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.getOrCreateDirectConversation(aliceProfile, bobProfile).getOrThrow()
        }

        // Alice sets typing indicator on
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.setTypingStatus(dmId, isTyping = true).getOrThrow()
        }

        // Bob observes Alice actively typing in real time
        signInTestUser(BOB_EMAIL)
        val bobObservedTyping = withTimeout(FLOW_TIMEOUT_MS) {
            bobRepo.observeConversation(dmId).first {
                it != null && aliceUid in it.activeTypingUserIds(bobUid)
            }!!
        }
        assertEquals("typing…", bobObservedTyping.formatTypingSummary(bobUid))

        // Alice clears typing status explicitly
        signInTestUser(ALICE_EMAIL)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.setTypingStatus(dmId, isTyping = false).getOrThrow()
        }
        val afterClear = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeConversation(dmId).first {
                it != null && aliceUid !in it.typingBy.orEmpty()
            }!!
        }
        assertTrue(afterClear.activeTypingUserIds(bobUid).isEmpty())

        // Alice starts typing again, then sends a message which atomically clears typingBy[aliceUid]
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.setTypingStatus(dmId, isTyping = true).getOrThrow()
        }
        val latestConv = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeConversation(dmId).first {
                it != null && aliceUid in it.typingBy.orEmpty()
            }!!
        }
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.sendTextMessage(latestConv, aliceProfile, "Just sent!").getOrThrow()
        }
        val afterSend = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeConversation(dmId).first {
                it != null && it.lastMessageText == "Just sent!" && aliceUid !in it.typingBy.orEmpty()
            }!!
        }
        assertFalse(aliceUid in afterSend.typingBy.orEmpty())
    }

    @Test
    fun observeConversations_unauthenticatedUser_throwsIllegalStateOrPermissionDenied() = runBlocking {
        auth.signOut()
        val repo = MessagingRepository(firestore, auth)
        try {
            withTimeout(FLOW_TIMEOUT_MS) { repo.observeConversations("someone").first() }
            fail("Expected failure when unauthenticated")
        } catch (e: Exception) {
            assertTrue(
                e is IllegalStateException || e.unwrapFirestoreException()?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
            )
        }
    }

    private companion object {
        const val ALICE_EMAIL = "alice_pulse@test.com"
        const val BOB_EMAIL = "bob_pulse@test.com"
        const val CHARLIE_EMAIL = "charlie_pulse@test.com"
        const val DEFAULT_TIMEOUT_MS = 5000L
        const val FLOW_TIMEOUT_MS = 3500L
    }
}
