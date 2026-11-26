package com.example.occ;

import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api")
public class ApiController {
    private final JdbcTemplate db;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    public ApiController(JdbcTemplate db) { this.db = db; }

    public record RegisterRequest(@NotBlank String name, @Email @NotBlank String email, @NotBlank @Size(min=6) String password) {}
    public record LoginRequest(@Email @NotBlank String email, @NotBlank String password) {}
    public record SubmitRequest(Map<Long,Integer> answers) {}
    public record CourseRequest(@NotBlank String title, String category, String level, String duration, String description, String objectives) {}
    public record TopicRequest(@NotBlank String title, String summary, String content) {}
    public record QuestionRequest(@NotBlank String question, @NotBlank String a, @NotBlank String b, @NotBlank String c, @NotBlank String d, int correctOption, String explanation) {}

    @PostMapping("/auth/register") public Map<String,Object> register(@Valid @RequestBody RegisterRequest r, HttpSession session) {
        String email=r.email().trim().toLowerCase(Locale.ROOT);
        if(db.queryForObject("SELECT COUNT(*) FROM users WHERE email=?",Integer.class,email)>0) throw new ResponseStatusException(HttpStatus.CONFLICT,"Email is already registered");
        db.update("INSERT INTO users(name,email,password_hash,role) VALUES(?,?,?,?)",r.name().trim(),email,encoder.encode(r.password()),"STUDENT");
        Long id=db.queryForObject("SELECT id FROM users WHERE email=?",Long.class,email); session.setAttribute("userId",id); session.setAttribute("role","STUDENT");
        return currentUser(session);
    }
    @PostMapping("/auth/login") public Map<String,Object> login(@Valid @RequestBody LoginRequest r,HttpSession session) {
        List<Map<String,Object>> rows=db.queryForList("SELECT * FROM users WHERE email=?",r.email().trim().toLowerCase(Locale.ROOT));
        if(rows.isEmpty() || !encoder.matches(r.password(),(String)rows.get(0).get("password_hash"))) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid email or password");
        Map<String,Object> u=rows.get(0); session.setAttribute("userId",((Number)u.get("id")).longValue()); session.setAttribute("role",u.get("role")); return currentUser(session);
    }
    @PostMapping("/auth/logout") public Map<String,Object> logout(HttpSession s){s.invalidate();return Map.of("message","Logged out");}
    @GetMapping("/me") public Map<String,Object> me(HttpSession s){return currentUser(s);}
    private Map<String,Object> currentUser(HttpSession s){Object id=s.getAttribute("userId"); if(id==null) return Map.of("authenticated",false); return db.queryForMap("SELECT id,name,email,role FROM users WHERE id=?",id);}
    private long user(HttpSession s){Object id=s.getAttribute("userId");if(id==null)throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Please log in");return ((Number)id).longValue();}
    private void admin(HttpSession s){user(s);if(!"ADMIN".equals(s.getAttribute("role")))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Administrator access required");}
    private void enrolled(long uid,long cid){if(db.queryForObject("SELECT COUNT(*) FROM enrollments WHERE user_id=? AND course_id=?",Integer.class,uid,cid)==0)throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Enroll in this course first");}
    private void topicUnlocked(long uid,long topicId){Map<String,Object> t=db.queryForMap("SELECT course_id,topic_order FROM topics WHERE id=?",topicId);int order=((Number)t.get("topic_order")).intValue();if(order>1){Integer done=db.queryForObject("SELECT COUNT(*) FROM topics prev JOIN topic_progress p ON p.topic_id=prev.id WHERE prev.course_id=? AND prev.topic_order=? AND p.user_id=? AND p.completed=TRUE",Integer.class,t.get("course_id"),order-1,uid);if(done==null||done==0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Complete the previous topic assessment to unlock this topic");}}

    @GetMapping("/courses") public List<Map<String,Object>> courses(){return db.queryForList("SELECT c.*, (SELECT COUNT(*) FROM topics t WHERE t.course_id=c.id) topic_count FROM courses c WHERE active=TRUE ORDER BY id");}
    @GetMapping("/courses/{id}") public Map<String,Object> course(@PathVariable long id){return db.queryForMap("SELECT c.*, (SELECT COUNT(*) FROM topics t WHERE t.course_id=c.id) topic_count FROM courses c WHERE c.id=? AND c.active=TRUE",id);}
    @PostMapping("/courses/{id}/enroll") public Map<String,Object> enroll(@PathVariable long id,HttpSession s){long uid=user(s);course(id);Integer n=db.queryForObject("SELECT COUNT(*) FROM enrollments WHERE user_id=? AND course_id=?",Integer.class,uid,id);if(n==null||n==0)db.update("INSERT INTO enrollments(user_id,course_id) VALUES(?,?)",uid,id);return Map.of("message","Successfully enrolled","courseId",id);}
    @GetMapping("/my/courses") public List<Map<String,Object>> myCourses(HttpSession s){long uid=user(s);return db.queryForList("SELECT c.*, (SELECT COUNT(*) FROM topics t WHERE t.course_id=c.id) topic_count, (SELECT COUNT(*) FROM topic_progress p JOIN topics t ON t.id=p.topic_id WHERE p.user_id=? AND t.course_id=c.id AND p.completed=TRUE) completed_topics FROM courses c JOIN enrollments e ON e.course_id=c.id WHERE e.user_id=? ORDER BY e.enrolled_at DESC",uid,uid);}
    @GetMapping("/courses/{id}/topics") public List<Map<String,Object>> topics(@PathVariable long id,HttpSession s){long uid=user(s);enrolled(uid,id);return db.queryForList("SELECT t.id,t.course_id,t.topic_order,t.title,t.summary,COALESCE(p.best_score,0) best_score,COALESCE(p.passed,FALSE) passed,COALESCE(p.completed,FALSE) completed,COALESCE(p.attempts,0) attempts,CASE WHEN t.topic_order=1 OR EXISTS (SELECT 1 FROM topics prev JOIN topic_progress pp ON pp.topic_id=prev.id WHERE prev.course_id=t.course_id AND prev.topic_order=t.topic_order-1 AND pp.user_id=? AND pp.completed=TRUE) THEN TRUE ELSE FALSE END available FROM topics t LEFT JOIN topic_progress p ON p.topic_id=t.id AND p.user_id=? WHERE t.course_id=? ORDER BY t.topic_order",uid,uid,id);}
    @GetMapping("/topics/{id}") public Map<String,Object> topic(@PathVariable long id,HttpSession s){long uid=user(s);Map<String,Object> t=db.queryForMap("SELECT t.*,c.id course_id FROM topics t JOIN courses c ON c.id=t.course_id WHERE t.id=?",id);enrolled(uid,((Number)t.get("course_id")).longValue());topicUnlocked(uid,id);return t;}
    @GetMapping("/topics/{id}/assessment") public List<Map<String,Object>> assessment(@PathVariable long id,HttpSession s){long uid=user(s);topic(id,s);return db.queryForList("SELECT id,question_text,option_a,option_b,option_c,option_d FROM questions WHERE topic_id=? ORDER BY id",id);}
    @PostMapping("/topics/{id}/assessment/submit") public Map<String,Object> submit(@PathVariable long id,@RequestBody SubmitRequest req,HttpSession s){long uid=user(s);topic(id,s);List<Map<String,Object>> qs=db.queryForList("SELECT id,correct_option,explanation FROM questions WHERE topic_id=?",id);if(qs.isEmpty())throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"No assessment configured");int correct=0;List<Map<String,Object>> feedback=new ArrayList<>();for(Map<String,Object> q:qs){long qid=((Number)q.get("id")).longValue();Integer answer=req.answers()==null?null:req.answers().get(qid);boolean ok=answer!=null && answer==((Number)q.get("correct_option")).intValue();if(ok)correct++;feedback.add(Map.of("questionId",qid,"correct",ok,"correctOption",q.get("correct_option"),"explanation",Objects.toString(q.get("explanation"),"")));}int score=(int)Math.round(correct*100.0/qs.size());boolean passed=score>=70;Integer existing=db.queryForObject("SELECT COUNT(*) FROM topic_progress WHERE user_id=? AND topic_id=?",Integer.class,uid,id);
        if(existing!=null && existing>0) db.update("UPDATE topic_progress SET attempts=attempts+1, best_score=CASE WHEN best_score>? THEN best_score ELSE ? END, passed=CASE WHEN ? THEN TRUE ELSE passed END, completed=CASE WHEN ? THEN TRUE ELSE completed END, updated_at=CURRENT_TIMESTAMP WHERE user_id=? AND topic_id=?",score,score,passed,passed,uid,id);
        else db.update("INSERT INTO topic_progress(user_id,topic_id,best_score,passed,completed,attempts) VALUES(?,?,?,?,?,1)",uid,id,score,passed,passed);
        return Map.of("score",score,"correct",correct,"total",qs.size(),"passed",passed,"passMark",70,"feedback",feedback,"message",passed?"Assessment passed. Topic completed.":"Not passed. Review the lesson and try again.");}
    @GetMapping("/my/progress") public List<Map<String,Object>> progress(HttpSession s){long uid=user(s);return db.queryForList("SELECT c.id course_id,c.title,c.duration,COUNT(t.id) total_topics,SUM(CASE WHEN p.completed=TRUE THEN 1 ELSE 0 END) completed_topics,COALESCE(ROUND(100.0*SUM(CASE WHEN p.completed=TRUE THEN 1 ELSE 0 END)/NULLIF(COUNT(t.id),0)),0) progress_percent,COALESCE(AVG(CASE WHEN p.attempts>0 THEN p.best_score END),0) average_score FROM enrollments e JOIN courses c ON c.id=e.course_id JOIN topics t ON t.course_id=c.id LEFT JOIN topic_progress p ON p.topic_id=t.id AND p.user_id=e.user_id WHERE e.user_id=? GROUP BY c.id,c.title,c.duration ORDER BY c.title",uid);}

    @PostMapping("/courses/{id}/certificate") public Map<String,Object> certificate(@PathVariable long id,HttpSession s){long uid=user(s);enrolled(uid,id);Integer total=db.queryForObject("SELECT COUNT(*) FROM topics WHERE course_id=?",Integer.class,id);Integer done=db.queryForObject("SELECT COUNT(*) FROM topic_progress p JOIN topics t ON t.id=p.topic_id WHERE p.user_id=? AND t.course_id=? AND p.completed=TRUE AND p.passed=TRUE",Integer.class,uid,id);if(total==null||total==0||!total.equals(done))throw new ResponseStatusException(HttpStatus.CONFLICT,"Complete and pass every topic assessment before requesting a certificate");List<Map<String,Object>> old=db.queryForList("SELECT * FROM certificates WHERE user_id=? AND course_id=?",uid,id);if(!old.isEmpty())return old.get(0);String code="OCC-"+UUID.randomUUID().toString().substring(0,8).toUpperCase(Locale.ROOT);db.update("INSERT INTO certificates(user_id,course_id,certificate_code) VALUES(?,?,?)",uid,id,code);return db.queryForMap("SELECT ce.id,ce.certificate_code,ce.issued_at,c.title course_title,u.name student_name FROM certificates ce JOIN courses c ON c.id=ce.course_id JOIN users u ON u.id=ce.user_id WHERE ce.user_id=? AND ce.course_id=?",uid,id);}
    @GetMapping("/my/certificates") public List<Map<String,Object>> certificates(HttpSession s){return db.queryForList("SELECT ce.id,ce.certificate_code,ce.issued_at,c.title course_title FROM certificates ce JOIN courses c ON c.id=ce.course_id WHERE ce.user_id=? ORDER BY ce.issued_at DESC",user(s));}
    @GetMapping("/certificates/verify/{code}") public Map<String,Object> verify(@PathVariable String code){List<Map<String,Object>> r=db.queryForList("SELECT ce.certificate_code,ce.issued_at,u.name student_name,c.title course_title FROM certificates ce JOIN users u ON u.id=ce.user_id JOIN courses c ON c.id=ce.course_id WHERE ce.certificate_code=?",code);return r.isEmpty()?Map.of("valid",false,"message","Certificate not found"):Map.of("valid",true,"certificate",r.get(0));}
    @GetMapping(value="/certificates/{id}/pdf",produces="application/pdf") public void certificatePdf(@PathVariable long id,HttpSession s,HttpServletResponse response)throws IOException{long uid=user(s);Map<String,Object> cert=db.queryForMap("SELECT ce.certificate_code,ce.issued_at,u.name student_name,c.title course_title FROM certificates ce JOIN users u ON u.id=ce.user_id JOIN courses c ON c.id=ce.course_id WHERE ce.id=? AND ce.user_id=?",id,uid);response.setContentType("application/pdf");response.setHeader("Content-Disposition","attachment; filename=certificate-"+URLEncoder.encode((String)cert.get("certificate_code"),StandardCharsets.UTF_8)+".pdf");try(PDDocument doc=new PDDocument()){PDPage page=new PDPage();doc.addPage(page);try(PDPageContentStream cs=new PDPageContentStream(doc,page)){write(cs,new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD),26,105,690,"CERTIFICATE OF COMPLETION");write(cs,new PDType1Font(Standard14Fonts.FontName.HELVETICA),15,175,620,"This is proudly presented to");write(cs,new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD),30,110,565,clean((String)cert.get("student_name")));write(cs,new PDType1Font(Standard14Fonts.FontName.HELVETICA),16,120,500,"for successfully completing the course");write(cs,new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD),23,100,455,clean((String)cert.get("course_title")));write(cs,new PDType1Font(Standard14Fonts.FontName.HELVETICA),13,150,390,"Issued: "+LocalDate.now()+"    Certificate ID: "+cert.get("certificate_code"));write(cs,new PDType1Font(Standard14Fonts.FontName.HELVETICA),11,155,330,"Verify at: http://localhost:8080/verify.html?code="+cert.get("certificate_code"));}doc.save(response.getOutputStream());}}
    private void write(PDPageContentStream cs,org.apache.pdfbox.pdmodel.font.PDFont font,int size,int x,int y,String text)throws IOException{cs.beginText();cs.setFont(font,size);cs.newLineAtOffset(x,y);cs.showText(text.length()>90?text.substring(0,90):text);cs.endText();}
    private String clean(String s){return s==null?"":s.replaceAll("[^\\x20-\\x7E]"," ");}

    @GetMapping("/admin/courses") public List<Map<String,Object>> adminCourses(HttpSession s){admin(s);return db.queryForList("SELECT id,title FROM courses ORDER BY title");}
    @GetMapping("/admin/topics") public List<Map<String,Object>> adminTopics(HttpSession s){admin(s);return db.queryForList("SELECT t.id,t.title,c.title course_title FROM topics t JOIN courses c ON c.id=t.course_id ORDER BY c.title,t.topic_order");}
    @PostMapping("/admin/courses") public Map<String,Object> addCourse(@RequestBody CourseRequest r,HttpSession s){admin(s);db.update("INSERT INTO courses(title,category,level,duration,description,objectives,active) VALUES(?,?,?,?,?,?,TRUE)",r.title(),r.category(),r.level(),r.duration(),r.description(),r.objectives());return Map.of("id",db.queryForObject("SELECT MAX(id) FROM courses",Long.class),"message","Course created");}
    @PostMapping("/admin/courses/{id}/topics") public Map<String,Object> addTopic(@PathVariable long id,@RequestBody TopicRequest r,HttpSession s){admin(s);Integer n=db.queryForObject("SELECT COALESCE(MAX(topic_order),0)+1 FROM topics WHERE course_id=?",Integer.class,id);db.update("INSERT INTO topics(course_id,topic_order,title,summary,content) VALUES(?,?,?,?,?)",id,n,r.title(),r.summary(),r.content());return Map.of("id",db.queryForObject("SELECT MAX(id) FROM topics",Long.class),"message","Topic created");}
    @PostMapping("/admin/topics/{id}/questions") public Map<String,Object> addQuestion(@PathVariable long id,@RequestBody QuestionRequest r,HttpSession s){admin(s);if(r.correctOption()<0||r.correctOption()>3)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"correctOption must be 0, 1, 2 or 3");db.update("INSERT INTO questions(topic_id,question_text,option_a,option_b,option_c,option_d,correct_option,explanation) VALUES(?,?,?,?,?,?,?,?)",id,r.question(),r.a(),r.b(),r.c(),r.d(),r.correctOption(),r.explanation());return Map.of("message","Question created");}
    @GetMapping("/admin/students") public List<Map<String,Object>> students(HttpSession s){admin(s);return db.queryForList("SELECT id,name,email,role,created_at FROM users ORDER BY created_at DESC");}
}
