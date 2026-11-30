package com.example.code.rules

import com.example.code.model.Campsite
import com.example.code.model.Role
import com.example.code.model.User

/*
Permission checks for the admin profile and campsite actions. Checks if the user can remove a
profile, campsite, and if the profile belongs to the user. No Firestore calls so they can be
unit tested.

Role: Permission Checker

Current Issues:
- None known
*/

/**
 * Checks whether a user is allowed to remove profiles
 *
 * @param actor the user performing the action
 * @return true if the actor is an admin
 */
fun canRemoveProfiles(actor: User): Boolean {
    return actor.hasRole(Role.ADMIN)
}

/**
 * Checks whether a user can remove a campsite and the campsite
 *
 * @param actor user performing the action
 * @param campsite the campsite being removed
 * @return `true` if the condition holds, `false` otherwise
 */
fun canRemoveCampsite(actor: User, campsite: Campsite): Boolean {
    return actor.hasRole(Role.ADMIN) || (actor.hasRole(Role.CAMP_OWNER) && campsite.ownerId == actor.deviceId)
}

/**
 * Checks whether a profile belongs to the actor, used to warn an admin before they remove
 * their own profile
 *
 * @param target the profile being viewed
 * @param actor the user performing the action
 * @return true if both have the same non empty device id
 */
fun isSelf(target: User, actor: User): Boolean {
    return target.deviceId.isNotEmpty() && target.deviceId == actor.deviceId
}
