package co.akoot.plugins.yap.listeners

import co.akoot.plugins.bluefox.BlueFox
import co.akoot.plugins.bluefox.extensions.mix
import co.akoot.plugins.bluefox.extensions.profile
import co.akoot.plugins.bluefox.util.*
import co.akoot.plugins.yap.Yap
import co.akoot.plugins.yap.extensions.asEmbed
import co.akoot.plugins.yap.extensions.username
import net.dv8tion.jda.api.EmbedBuilder
import net.dv8tion.jda.api.audit.ActionType
import net.dv8tion.jda.api.entities.channel.ChannelType
import net.dv8tion.jda.api.events.channel.ChannelCreateEvent
import net.dv8tion.jda.api.events.channel.ChannelDeleteEvent
import net.dv8tion.jda.api.events.guild.member.GuildMemberRemoveEvent
import net.dv8tion.jda.api.events.message.MessageReceivedEvent
import net.dv8tion.jda.api.events.session.ReadyEvent
import net.dv8tion.jda.api.events.session.SessionDisconnectEvent
import net.dv8tion.jda.api.hooks.ListenerAdapter
import net.kyori.adventure.text.format.TextColor
import java.time.Duration
import java.time.Instant

class DiscordListener(val plugin: Yap) : ListenerAdapter() {
    private val auditLookBack = Duration.ofSeconds(10)

    override fun onGuildMemberRemove(event: GuildMemberRemoveEvent) {
        val user = event.user
        event.guild.retrieveAuditLogs()
            .limit(5)
            .queue { entries ->
                val now = Instant.now()
                val entry = entries.firstOrNull { entry ->
                    entry.targetIdLong == user.idLong &&
                            Duration.between(entry.timeCreated.toInstant(), now) < auditLookBack
                }
                val moderator = entry?.user

                val embed = when (entry?.type) {
                    ActionType.KICK -> {
                        EmbedBuilder().apply {
                            setAuthor(
                                "Good riddance, ${user.effectiveName} was kicked!",
                                null,
                                moderator?.effectiveAvatarUrl
                            )
                            setImage(user.effectiveAvatarUrl)
                            setDescription("Thank you ${moderator?.effectiveName ?: "Anonymous"}, I sure hope @${user.name} learns their lesson!")
                            setFooter(entry.reason?.let { "\"$it\" - @${moderator?.name ?: "anonymous"}" })
                            setColor(0xfc6305)
                        }.build()

                    }

                    ActionType.BAN -> {
                        EmbedBuilder().apply {
                            setAuthor(
                                "And stay out! ${user.effectiveName} was BANNED!",
                                null,
                                moderator?.effectiveAvatarUrl
                            )
                            setImage(user.effectiveAvatarUrl)
                            setDescription("Thank you ${moderator?.effectiveName ?: "Anonymous"}, may that vagabond @${user.name} find a dumpster to lay in, away from here!")
                            setFooter(entry.reason?.let { "\"$it\" - @${moderator?.name ?: "anonymous"}" })
                            setColor(0xf22602)
                        }.build()
                    }

                    else -> {
                        event.user.asEmbed(
                            "This is so sad, ${user.effectiveName} has left us...",
                            "Rest in peace, @${user.name}. *You may be missed...*",
                            smallPic = false,
                            color = java.awt.Color(
                                0x487587
                            )
                        )
                    }
                }
                BlueFox.instance.sendEmbed(embed, channel = "logs")
            }
    }

    override fun onMessageReceived(event: MessageReceivedEvent) {
        if (event.message.author.idLong == BlueFox.jda?.selfUser?.idLong) return
        val author = event.author
        val authorId = author.idLong
        val message = event.message.contentStripped
        if (event.channel != BlueFox.channels["minecraft"]) return
        val viewers = plugin.server.onlinePlayers.filterNot {
            authorId in it.profile.ignoredDiscordUsers
        }
        val member = event.member

        val color: TextColor? = member?.let {
            val roles = it.roles.map { role -> role.name.lowercase() }
            if ("admin" in roles) getColor("discordAdmin")
            else if ("elite" in roles) getColor("discordElite")
            else if ("mod" in roles) getColor("discordMod")
            else if ("donator" in roles) getColor("discordDonator")
            else null
        }?.mix(Color.Month)

        val prefix = mutableListOf(color + "◆ ")
        if (member == null) {
            prefix += color(event.author.username, null)
        } else {
            val shift = member.primaryRole?.colors?.isHolographic == true
            val colors = member.primaryRole?.textColors ?: (null to null)
            val name = member.nickname ?: author.username
            prefix += color(name, randomShift = shift, colors.first, colors.second)
        }
        prefix += color + " » "
        prefix += message.parse()
        val index = plugin.broadcast(prefix, viewers = viewers)
        Yap.discordMessages[index] = event.messageIdLong
    }

    override fun onReady(event: ReadyEvent) {
        BlueFox.channels["minecraft"]?.sendMessageEmbeds(
            BlueFox.instance.embed(
                "Server Started!",
                0xfbbf3a,
                "https://em-content.zobj.net/source/apple/453/sun_2600-fe0f.png"
            )
        )
    }

    override fun onSessionDisconnect(event: SessionDisconnectEvent) {
        BlueFox.channels["minecraft"]?.sendMessageEmbeds(
            BlueFox.instance.embed(
                "Session Disconnected!",
                0x0,
                "https://em-content.zobj.net/source/google/481/electric-plug_1f50c.png"
            )
        )
    }

    override fun onChannelCreate(event: ChannelCreateEvent) {
        if (event.channelType != ChannelType.TEXT) return
        BlueFox.channels += event.channel.name to event.channel.asTextChannel()
    }

    override fun onChannelDelete(event: ChannelDeleteEvent) {
        if (event.channelType != ChannelType.TEXT) return
        BlueFox.channels -= event.channel.name
    }
}