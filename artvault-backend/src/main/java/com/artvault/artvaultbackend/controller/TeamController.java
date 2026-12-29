package com.artvault.artvaultbackend.controller;

import com.artvault.artvaultbackend.entity.*;
import com.artvault.artvaultbackend.repository.UserRepository;
import com.artvault.artvaultbackend.service.AdminAuthorizationService;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.HttpSession;
import jakarta.transaction.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;
import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Team APIs enforce all membership and role rules on the server. */
@RestController
@RequestMapping("/api/teams")
public class TeamController {
    private static final int MAX_MEMBERS = 15;
    private final EntityManager em;
    private final UserRepository users;
    private final AdminAuthorizationService adminAuth;
    private final Cloudinary cloudinary;
    public TeamController(EntityManager em, UserRepository users, AdminAuthorizationService adminAuth, Cloudinary cloudinary) {
        this.em=em; this.users=users; this.adminAuth=adminAuth; this.cloudinary=cloudinary;
    }

    @GetMapping public List<Map<String,Object>> list(HttpSession session) {
        User current=currentUser(session); List<Team> teams;
        if(isAdmin(current)) teams=em.createQuery("select t from Team t order by t.createdAt desc",Team.class).getResultList();
        else teams=em.createQuery("select t from Team t where t.leaderUserId=:uid or t.id in (select m.teamId from TeamMember m where m.userId=:uid) order by t.createdAt desc",Team.class).setParameter("uid",current.getId()).getResultList();
        return teams.stream().map(this::teamView).toList();
    }
    @GetMapping("/me") public Map<String,Object> myTeam(HttpSession session) {
        User u=currentUser(session);
        List<Team> found=em.createQuery("select t from Team t where t.leaderUserId=:uid or t.id in (select m.teamId from TeamMember m where m.userId=:uid)",Team.class).setParameter("uid",u.getId()).setMaxResults(1).getResultList();
        return found.isEmpty()?Collections.singletonMap("team",null):Map.of("team",teamView(found.get(0)));
    }
    @PostMapping @Transactional public Map<String,Object> create(@RequestBody(required=false) TeamRequest r,HttpSession session) {
        User u=currentUser(session);
        if(r==null||blank(r.name())||r.name().trim().length()>60) throw bad("Team name is required (maximum 60 characters).");
        if(hasActiveTeam(u.getId())) throw conflict("A user can belong to only one active team.");
        Team t=new Team(); t.name=r.name().trim(); t.description=r.description()==null?"":r.description().trim();
        if(t.description.length()>500) throw bad("Team description is too long.");
        t.leaderUserId=u.getId(); em.persist(t); em.flush(); log(t.id,u.getId(),"TEAM_CREATED","Created team "+t.name); return teamView(t);
    }
    @GetMapping("/{teamId}/eligible-users")
    public List<Map<String,Object>> eligibleUsers(@PathVariable Long teamId,@RequestParam(required=false) String q,HttpSession session) {
        User actor=currentUser(session);requireManager(findTeam(teamId),actor);
        Set<Long> assigned=new HashSet<>(em.createQuery("select t.leaderUserId from Team t",Long.class).getResultList());
        assigned.addAll(em.createQuery("select m.userId from TeamMember m",Long.class).getResultList());
        String needle=q==null?"":q.trim().toLowerCase(Locale.ROOT);
        return users.findAll().stream().filter(u->"USER".equals(u.getRole())&&!assigned.contains(u.getId()))
                .filter(u->needle.isEmpty()||u.getUsername().toLowerCase(Locale.ROOT).contains(needle))
                .limit(50).map(u->Map.<String,Object>of("id",u.getId(),"username",u.getUsername())).toList();
    }

    @GetMapping("/invitations/me") public List<Map<String,Object>> myInvitations(HttpSession session) {
        User u=currentUser(session);
        return em.createQuery("select i from TeamInvitation i where i.invitedUserId=:uid and i.status='PENDING' order by i.createdAt desc",TeamInvitation.class).setParameter("uid",u.getId()).getResultList().stream().map(i->{Team t=em.find(Team.class,i.teamId);return Map.<String,Object>of("id",i.id,"teamId",i.teamId,"teamName",t==null?"Unavailable team":t.name,"invitedByUserId",i.invitedByUserId,"status",i.status,"createdAt",i.createdAt);}).toList();
    }
    @PostMapping("/{teamId}/invitations/{userId}") @Transactional public Map<String,Object> invite(@PathVariable Long teamId,@PathVariable Long userId,HttpSession session) {
        User actor=currentUser(session); Team t=findTeam(teamId); requireManager(t,actor);
        User target=users.findById(userId).orElseThrow(()->notFound("User not found."));
        if(Objects.equals(t.leaderUserId,userId)) throw bad("The team leader is already part of this team.");
        if(hasActiveTeam(userId)) throw conflict("This user already belongs to an active team.");
        if(memberCount(teamId)>=MAX_MEMBERS) throw conflict("This team already has its maximum of 15 members.");
        Long pending=em.createQuery("select count(i) from TeamInvitation i where i.teamId=:tid and i.invitedUserId=:uid and i.status='PENDING'",Long.class).setParameter("tid",teamId).setParameter("uid",userId).getSingleResult();
        if(pending>0) throw conflict("An invitation is already pending for this user.");
        TeamInvitation i=new TeamInvitation();i.teamId=teamId;i.invitedUserId=target.getId();i.invitedByUserId=actor.getId();em.persist(i);
        log(teamId,actor.getId(),"INVITATION_SENT","Invited "+target.getUsername());return Map.of("message","Team invitation sent.","invitationId",i.id);
    }
    @PostMapping("/invitations/{invitationId}/respond") @Transactional public Map<String,Object> respond(@PathVariable Long invitationId,@RequestBody(required=false) InvitationResponse r,HttpSession session) {
        User u=currentUser(session);TeamInvitation i=em.find(TeamInvitation.class,invitationId);
        if(i==null) throw notFound("Invitation not found.");
        if(!Objects.equals(i.invitedUserId,u.getId())) throw forbidden("This invitation belongs to another user.");
        if(!"PENDING".equals(i.status)) throw conflict("This invitation has already been processed.");
        boolean accept=r!=null&&r.accept();
        if(accept){Team t=findTeam(i.teamId);if(hasActiveTeam(u.getId()))throw conflict("Leave your current team before accepting another invitation.");if(memberCount(t.id)>=MAX_MEMBERS)throw conflict("The team is now full (15 members).");TeamMember m=new TeamMember();m.teamId=t.id;m.userId=u.getId();em.persist(m);i.status="ACCEPTED";log(t.id,u.getId(),"MEMBER_JOINED",u.getUsername()+" joined the team.");}
        else{i.status="REJECTED";log(i.teamId,u.getId(),"INVITATION_DECLINED",u.getUsername()+" declined an invitation.");}
        return Map.of("message",accept?"You joined the team.":"Invitation declined.","status",i.status);
    }
    @DeleteMapping("/{teamId}/members/{userId}") @Transactional public Map<String,String> removeMember(@PathVariable Long teamId,@PathVariable Long userId,HttpSession session) {
        User actor=currentUser(session);Team t=findTeam(teamId);requireManager(t,actor);
        if(Objects.equals(t.leaderUserId,userId))throw bad("The team leader cannot be removed as a member.");
        List<TeamMember> rows=em.createQuery("select m from TeamMember m where m.teamId=:tid and m.userId=:uid",TeamMember.class).setParameter("tid",teamId).setParameter("uid",userId).getResultList();
        if(rows.isEmpty())throw notFound("Team member not found.");
        User removed=users.findById(userId).orElse(null);rows.forEach(em::remove);log(teamId,actor.getId(),"MEMBER_REMOVED","Removed "+(removed==null?"user "+userId:removed.getUsername()));return Map.of("message","Team member removed.");
    }
    private static final Set<String> CHAT_CHANNELS = Set.of("general","character-designs","story-script","wip-feedback","references");
    private static final Map<Long, CopyOnWriteArrayList<SseEmitter>> TEAM_STREAMS = new ConcurrentHashMap<>();

    @GetMapping(value="/{teamId}/messages/events", produces=MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamMessages(@PathVariable Long teamId,
            @RequestParam(defaultValue="general") String channel, HttpSession session) {
        User viewer=currentUser(session);
        requireTeamReadAccess(findTeam(teamId),viewer);
        String key=normalChannel(channel);
        SseEmitter emitter=new SseEmitter(0L);
        CopyOnWriteArrayList<SseEmitter> streams=TEAM_STREAMS.computeIfAbsent(teamId,id->new CopyOnWriteArrayList<>());
        streams.add(emitter);
        Runnable remove=()->{
            streams.remove(emitter);
            if(streams.isEmpty())TEAM_STREAMS.remove(teamId,streams);
        };
        emitter.onCompletion(remove);
        emitter.onTimeout(remove);
        emitter.onError(error->remove.run());
        try { emitter.send(SseEmitter.event().name("ready").data(Map.of("teamId",teamId,"channel",key))); }
        catch(Exception error){remove.run();emitter.completeWithError(error);}
        return emitter;
    }

    private void publishTeamEvent(Long teamId,String channel,Long messageId,String eventType) {
        CopyOnWriteArrayList<SseEmitter> streams=TEAM_STREAMS.get(teamId);
        if(streams==null)return;
        Map<String,Object> event=Map.of("teamId",teamId,"channel",channel,"messageId",messageId,"type",eventType);
        for(SseEmitter emitter:streams) {
            try { emitter.send(SseEmitter.event().name("team-chat").data(event)); }
            catch(Exception error){streams.remove(emitter);emitter.completeWithError(error);}
        }
    }

    @GetMapping("/{teamId}/messages")
    public List<Map<String,Object>> messages(@PathVariable Long teamId,
            @RequestParam(defaultValue="general") String channel,
            @RequestParam(required=false) Long parentId, HttpSession session) {
        User u=currentUser(session);requireTeamReadAccess(findTeam(teamId),u);
        String key=normalChannel(channel);
        String jpql=parentId==null
                ? "select m from TeamMessage m where m.teamId=:tid and m.channelKey=:channel and m.parentMessageId is null order by m.createdAt desc"
                : "select m from TeamMessage m where m.teamId=:tid and m.channelKey=:channel and m.parentMessageId=:parent order by m.createdAt asc";
        var query=em.createQuery(jpql,TeamMessage.class).setParameter("tid",teamId).setParameter("channel",key).setMaxResults(100);
        if(parentId!=null){TeamMessage parent=em.find(TeamMessage.class,parentId);if(parent==null||!Objects.equals(parent.teamId,teamId))throw notFound("Parent message not found.");query.setParameter("parent",parentId);}
        List<TeamMessage> rows=query.getResultList();if(parentId==null)Collections.reverse(rows);
        return rows.stream().map(m->messageView(m,u.getId())).toList();
    }

    @PostMapping("/{teamId}/messages") @Transactional
    public Map<String,Object> sendMessage(@PathVariable Long teamId,@RequestBody(required=false) MessageRequest r,HttpSession session) {
        User u=currentUser(session);requireTeamAccess(findTeam(teamId),u);
        if(r==null||blank(r.body())||r.body().trim().length()>1000)throw bad("Message must contain 1–1000 characters.");
        String channel=normalChannel(r.channel());
        if(r.parentMessageId()!=null){TeamMessage parent=em.find(TeamMessage.class,r.parentMessageId());if(parent==null||!Objects.equals(parent.teamId,teamId)||!Objects.equals(parent.channelKey,channel))throw bad("Thread parent must belong to this team and channel.");}
        TeamMessage m=new TeamMessage();m.teamId=teamId;m.senderUserId=u.getId();m.body=r.body().trim();m.channelKey=channel;m.parentMessageId=r.parentMessageId();em.persist(m);
        return messageView(m,u.getId());
    }

    @PostMapping(value="/{teamId}/messages/attachment", consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public Map<String,Object> uploadMessageAttachment(@PathVariable Long teamId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue="general") String channel,
            @RequestParam(required=false) Long parentMessageId,
            @RequestParam(defaultValue="") String caption,
            HttpSession session) throws java.io.IOException {
        User u=currentUser(session);requireTeamAccess(findTeam(teamId),u);
        String key=normalChannel(channel);
        if(file==null||file.isEmpty())throw bad("Choose an image to share.");
        if(file.getSize()>10L*1024*1024)throw bad("Team artwork must be 10 MB or smaller.");
        if(caption.trim().length()>1000)throw bad("Caption cannot exceed 1000 characters.");
        byte[] bytes=file.getBytes();
        String type=detectTeamImageType(bytes);
        if(type==null)throw bad("Only JPG, PNG and WEBP images are allowed.");
        if(file.getContentType()!=null&&!file.getContentType().equalsIgnoreCase(type))throw bad("Image content does not match its file type.");
        if(parentMessageId!=null){TeamMessage parent=em.find(TeamMessage.class,parentMessageId);if(parent==null||!Objects.equals(parent.teamId,teamId)||!Objects.equals(parent.channelKey,key))throw bad("Thread parent must belong to this team and channel.");}
        Map upload=cloudinary.uploader().upload(bytes,ObjectUtils.asMap("folder","artvault/team-chat","resource_type","image"));
        Object url=upload.get("secure_url");Object publicId=upload.get("public_id");
        if(url==null||publicId==null)throw new IllegalStateException("Team artwork upload failed.");
        TeamMessage message=new TeamMessage();message.teamId=teamId;message.senderUserId=u.getId();message.body=caption.trim();message.channelKey=key;message.parentMessageId=parentMessageId;message.imageUrl=url.toString();message.cloudinaryPublicId=publicId.toString();
        try { em.persist(message);em.flush();publishTeamEvent(teamId,key,message.id,"attachment");return messageView(message,u.getId()); }
        catch(RuntimeException failure){try{cloudinary.uploader().destroy(publicId.toString(),ObjectUtils.asMap("resource_type","image","invalidate",true));}catch(Exception cleanup){failure.addSuppressed(cleanup);}throw failure;}
    }
    private String detectTeamImageType(byte[] b) {
        if(b==null||b.length<12)return null;
        if((b[0]&255)==255&&(b[1]&255)==216&&(b[2]&255)==255)return "image/jpeg";
        if((b[0]&255)==137&&b[1]=='P'&&b[2]=='N'&&b[3]=='G'&&b[4]==13&&b[5]==10&&b[6]==26&&b[7]==10)return "image/png";
        if(b[0]=='R'&&b[1]=='I'&&b[2]=='F'&&b[3]=='F'&&b[8]=='W'&&b[9]=='E'&&b[10]=='B'&&b[11]=='P')return "image/webp";
        return null;
    }

    @PostMapping("/{teamId}/messages/{messageId}/reactions") @Transactional
    public Map<String,Object> toggleReaction(@PathVariable Long teamId,@PathVariable Long messageId,
            @RequestBody(required=false) ReactionRequest request,HttpSession session) {
        User u=currentUser(session);requireTeamAccess(findTeam(teamId),u);
        TeamMessage message=em.find(TeamMessage.class,messageId);
        if(message==null||!Objects.equals(message.teamId,teamId))throw notFound("Message not found.");
        String emoji=request==null?null:request.emoji();
        if(emoji==null||!Set.of("❤️","🔥","👏","😂").contains(emoji))throw bad("Unsupported reaction.");
        List<TeamMessageReaction> existing=em.createQuery("select r from TeamMessageReaction r where r.messageId=:mid and r.userId=:uid and r.emoji=:emoji",TeamMessageReaction.class)
                .setParameter("mid",messageId).setParameter("uid",u.getId()).setParameter("emoji",emoji).getResultList();
        if(existing.isEmpty()){TeamMessageReaction reaction=new TeamMessageReaction();reaction.messageId=messageId;reaction.userId=u.getId();reaction.emoji=emoji;em.persist(reaction);}
        else existing.forEach(em::remove);
        return Map.of("messageId",messageId,"reactions",reactionSummary(messageId,u.getId()));
    }

    private Map<String,Object> messageView(TeamMessage m,Long viewerId) {
        Map<String,Object> out=new HashMap<>();out.put("id",m.id);out.put("senderUserId",m.senderUserId);out.put("sender",username(m.senderUserId));
        out.put("body",m.body);out.put("imageUrl",m.imageUrl);out.put("createdAt",m.createdAt);out.put("channel",m.channelKey);out.put("parentMessageId",m.parentMessageId);
        out.put("replyCount",em.createQuery("select count(x) from TeamMessage x where x.parentMessageId=:pid",Long.class).setParameter("pid",m.id).getSingleResult());
        out.put("reactions",reactionSummary(m.id,viewerId));return out;
    }
    private List<Map<String,Object>> reactionSummary(Long messageId,Long viewerId) {
        List<Object[]> rows=em.createQuery("select r.emoji,count(r),sum(case when r.userId=:uid then 1 else 0 end) from TeamMessageReaction r where r.messageId=:mid group by r.emoji",Object[].class)
                .setParameter("mid",messageId).setParameter("uid",viewerId).getResultList();
        return rows.stream().map(row->Map.<String,Object>of("emoji",row[0],"count",row[1],"reactedByMe",row[2]!=null&&((Number)row[2]).longValue()>0)).toList();
    }
    private String normalChannel(String channel) {
        String key=channel==null||channel.isBlank()?"general":channel.trim().toLowerCase(Locale.ROOT);
        if(!CHAT_CHANNELS.contains(key))throw bad("Unknown team chat channel.");return key;
    }
    @GetMapping("/{teamId}/matches") public List<Map<String,Object>> matches(@PathVariable Long teamId,HttpSession session) {
        User u=currentUser(session);if(!isAdmin(u))requireTeamAccess(findTeam(teamId),u);
        return em.createQuery("select m from TeamMatch m where m.teamId=:tid order by m.playedAt desc",TeamMatch.class).setParameter("tid",teamId).getResultList().stream().map(this::matchView).toList();
    }
    @PostMapping("/{teamId}/matches") @Transactional public Map<String,Object> addMatch(@PathVariable Long teamId,@RequestBody(required=false) MatchRequest r,HttpSession session) {
        User actor=currentUser(session);Team t=findTeam(teamId);requireManager(t,actor);
        if(r==null||blank(r.opponent())||r.opponent().trim().length()>100)throw bad("Opponent name is required.");
        String result=r.result()==null?"":r.result().trim().toUpperCase(Locale.ROOT);if(!Set.of("WIN","LOSS","DRAW").contains(result))throw bad("Result must be WIN, LOSS or DRAW.");
        int points=r.points()==null?0:r.points();if(points<0||points>10000)throw bad("Points must be between 0 and 10000.");
        TeamMatch m=new TeamMatch();m.teamId=teamId;m.opponent=r.opponent().trim();m.result=result;m.points=points;m.playedAt=r.playedAt()==null?LocalDateTime.now():r.playedAt();em.persist(m);log(teamId,actor.getId(),"MATCH_RECORDED",result+" against "+m.opponent);return matchView(m);
    }
    @GetMapping("/{teamId}/activity") public List<Map<String,Object>> activity(@PathVariable Long teamId,HttpSession session) {
        User u=currentUser(session);Team t=findTeam(teamId);if(!isAdmin(u))requireTeamAccess(t,u);
        return em.createQuery("select a from TeamActivity a where a.teamId=:tid order by a.createdAt desc",TeamActivity.class).setParameter("tid",teamId).setMaxResults(100).getResultList().stream().map(a->Map.<String,Object>of("id",a.id,"actorUserId",a.actorUserId,"actor",username(a.actorUserId),"action",a.action,"details",a.details==null?"":a.details,"createdAt",a.createdAt)).toList();
    }
    @GetMapping("/leaderboard") public List<Map<String,Object>> leaderboard(HttpSession session) {
        currentUser(session);List<Team> teams=em.createQuery("select t from Team t",Team.class).getResultList();List<Map<String,Object>> out=new ArrayList<>();
        for(Team t:teams){Object[] s=em.createQuery("select count(m),coalesce(sum(m.points),0),sum(case when m.result='WIN' then 1 else 0 end) from TeamMatch m where m.teamId=:tid",Object[].class).setParameter("tid",t.id).getSingleResult();out.add(Map.of("teamId",t.id,"teamName",t.name,"leader",username(t.leaderUserId),"matches",s[0]==null?0L:s[0],"points",s[1]==null?0L:s[1],"wins",s[2]==null?0L:s[2]));}
        out.sort((a,b)->Long.compare(((Number)b.get("points")).longValue(),((Number)a.get("points")).longValue()));return out;
    }
    @PutMapping("/{teamId}") @Transactional
    public Map<String,Object> updateTeam(@PathVariable Long teamId,@RequestBody(required=false) TeamRequest r,HttpSession session) {
        User actor=currentUser(session);Team t=findTeam(teamId);requireManager(t,actor);
        if(r==null||blank(r.name())||r.name().trim().length()>60)throw bad("Team name is required (maximum 60 characters).");
        String description=r.description()==null?"":r.description().trim();if(description.length()>500)throw bad("Team description is too long.");
        t.name=r.name().trim();t.description=description;log(teamId,actor.getId(),"TEAM_UPDATED","Updated team details.");return teamView(t);
    }
    @PostMapping("/{teamId}/leave") @Transactional
    public Map<String,String> leaveTeam(@PathVariable Long teamId,HttpSession session) {
        User u=currentUser(session);Team t=findTeam(teamId);
        if(Objects.equals(t.leaderUserId,u.getId()))throw bad("The Team Leader cannot leave their own team. Contact the Super Admin for a leadership change.");
        List<TeamMember> rows=em.createQuery("select m from TeamMember m where m.teamId=:tid and m.userId=:uid",TeamMember.class).setParameter("tid",teamId).setParameter("uid",u.getId()).getResultList();
        if(rows.isEmpty())throw notFound("You are not a member of this team.");
        rows.forEach(em::remove);log(teamId,u.getId(),"MEMBER_LEFT",u.getUsername()+" left the team.");return Map.of("message","You left the team.");
    }
    @DeleteMapping("/{teamId}") @Transactional
    public Map<String,String> deleteTeam(@PathVariable Long teamId,HttpSession session) {
        User actor=currentUser(session);if(!isOwner(actor))throw forbidden("Only the Super Admin can delete a team.");
        Team t=findTeam(teamId);
        em.createQuery("delete from TeamActivity a where a.teamId=:tid").setParameter("tid",teamId).executeUpdate();
        em.createQuery("delete from TeamMessageReaction r where r.messageId in (select m.id from TeamMessage m where m.teamId=:tid)").setParameter("tid",teamId).executeUpdate();
        em.createQuery("delete from TeamMessage m where m.teamId=:tid").setParameter("tid",teamId).executeUpdate();
        em.createQuery("delete from TeamMatch m where m.teamId=:tid").setParameter("tid",teamId).executeUpdate();
        em.createQuery("delete from TeamInvitation i where i.teamId=:tid").setParameter("tid",teamId).executeUpdate();
        em.createQuery("delete from TeamMember m where m.teamId=:tid").setParameter("tid",teamId).executeUpdate();
        em.remove(t);return Map.of("message","Team and its team-only records were deleted.");
    }

    private Map<String,Object> teamView(Team t) {
        List<TeamMember> members=em.createQuery("select m from TeamMember m where m.teamId=:tid order by m.joinedAt",TeamMember.class).setParameter("tid",t.id).getResultList();
        List<Map<String,Object>> views=members.stream().map(m->{User u=users.findById(m.userId).orElse(null);return Map.<String,Object>of("userId",m.userId,"username",u==null?"Unknown":u.getUsername(),"joinedAt",m.joinedAt);}).toList();
        return Map.of("id",t.id,"name",t.name,"description",t.description==null?"":t.description,"leaderUserId",t.leaderUserId,"leader",username(t.leaderUserId),"memberCount",members.size(),"maxMembers",MAX_MEMBERS,"totalCapacity",MAX_MEMBERS+1,"members",views,"createdAt",t.createdAt);
    }
    private Map<String,Object> matchView(TeamMatch m){return Map.of("id",m.id,"opponent",m.opponent,"result",m.result,"points",m.points,"playedAt",m.playedAt);}
    private User currentUser(HttpSession s){Object id=s.getAttribute("userId");if(!(id instanceof Long))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Please log in first.");return users.findById((Long)id).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"User account not found."));}
    private boolean isAdmin(User u){return "ADMIN".equals(u.getRole())||adminAuth.isOwner(u);}
    private boolean isOwner(User u){return adminAuth.isOwner(u);}
    private Team findTeam(Long id){Team t=em.find(Team.class,id);if(t==null)throw notFound("Team not found.");return t;}
    private long memberCount(Long id){return em.createQuery("select count(m) from TeamMember m where m.teamId=:tid",Long.class).setParameter("tid",id).getSingleResult();}
    private boolean hasActiveTeam(Long id){if(em.createQuery("select count(t) from Team t where t.leaderUserId=:uid",Long.class).setParameter("uid",id).getSingleResult()>0)return true;return em.createQuery("select count(m) from TeamMember m where m.userId=:uid",Long.class).setParameter("uid",id).getSingleResult()>0;}
    private void requireTeamReadAccess(Team t,User u){if(isAdmin(u))return;requireTeamAccess(t,u);}
    private void requireTeamAccess(Team t,User u){if(isOwner(u)||Objects.equals(t.leaderUserId,u.getId()))return;Long n=em.createQuery("select count(m) from TeamMember m where m.teamId=:tid and m.userId=:uid",Long.class).setParameter("tid",t.id).setParameter("uid",u.getId()).getSingleResult();if(n==0)throw forbidden("You are not a member of this team.");}
    private void requireManager(Team t,User u){if(isOwner(u)||Objects.equals(t.leaderUserId,u.getId()))return;throw forbidden("Only this team's leader or the Super Admin can manage it.");}
    private void log(Long team,Long actor,String action,String details){TeamActivity a=new TeamActivity();a.teamId=team;a.actorUserId=actor;a.action=action;a.details=details;em.persist(a);}
    private String username(Long id){return users.findById(id).map(User::getUsername).orElse("Unknown");}
    private boolean blank(String s){return s==null||s.isBlank();}
    private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
    private ResponseStatusException forbidden(String m){return new ResponseStatusException(HttpStatus.FORBIDDEN,m);}
    private ResponseStatusException conflict(String m){return new ResponseStatusException(HttpStatus.CONFLICT,m);}
    private ResponseStatusException notFound(String m){return new ResponseStatusException(HttpStatus.NOT_FOUND,m);}
    public record TeamRequest(String name,String description){}
    public record InvitationResponse(boolean accept){}
    public record MessageRequest(String body,String channel,Long parentMessageId){}
    public record ReactionRequest(String emoji){}
    public record MatchRequest(String opponent,String result,Integer points,LocalDateTime playedAt){}
}