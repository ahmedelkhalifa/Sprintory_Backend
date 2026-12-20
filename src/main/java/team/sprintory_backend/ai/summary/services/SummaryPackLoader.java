package team.sprintory_backend.ai.summary.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import team.sprintory_backend.ai.agent.tools.AgentRun;
import team.sprintory_backend.ai.agent.tools.AiSources;
import team.sprintory_backend.ai.agent.tools.AiToolContext;
import team.sprintory_backend.ai.engine.*;
import team.sprintory_backend.ai.models.*;
import team.sprintory_backend.ai.services.RiskFactsLoader;
import team.sprintory_backend.ai.summary.dto.SummaryDtos.*;
import team.sprintory_backend.ai.summary.repositories.SummaryStore;
import team.sprintory_backend.project.models.ProjectLifecycleState;
import team.sprintory_backend.project.services.ProjectAccessResult;
import team.sprintory_backend.report.dto.ProgressReportResponse;
import team.sprintory_backend.report.dto.SprintReportResponse;
import team.sprintory_backend.report.repositories.ProgressReportRepository;
import team.sprintory_backend.report.services.ProgressReportService;
import team.sprintory_backend.report.services.SprintReportService;
import team.sprintory_backend.sprint.models.BurndownDays;
import team.sprintory_backend.sprint.models.BurndownUnit;
import team.sprintory_backend.sprint.services.SprintService;
import team.sprintory_backend.user.models.User;

import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class SummaryPackLoader {
    private final ProgressReportService progress;
    private final ProgressReportRepository progressRepository;
    private final SprintReportService sprintReports;
    private final SprintService sprints;
    private final RiskFactsLoader riskFacts;
    private final DelayRiskRule delays;
    private final BottleneckRule bottlenecks;
    private final AiSources links;
    private final SummaryStore store;
    private static final int EVIDENCE_LIMIT=3;

    /** Called inside one read-only REPEATABLE_READ snapshot. */
    public SummaryPack load(User user,ProjectAccessResult access,Kind kind,Long sprintId) {
        long project=access.project().getId();
        LocalDate today=LocalDate.now(), from=null,to=null;
        List<KeyNumber> numbers=new ArrayList<>();
        List<String> facts=new ArrayList<>();
        Set<InsightSource> sources=new LinkedHashSet<>();
        AiToolContext context=new AiToolContext(user,access,new AgentRun());
        facts.add("Project status: "+access.project().getLifecycleStatus()+".");
        boolean active=access.project().getLifecycleStatus()==ProjectLifecycleState.ACTIVE;
        List<Insight> findings=active?findings(user,access,today,sprintId):List.of();
        Set<String> riskKeys=findings.stream().map(Insight::key).collect(Collectors.toSet());
        List<String> riskText=new ArrayList<>();
        for(Insight i:findings.stream().limit(EVIDENCE_LIMIT).toList()) {
            // Public in-progress-person findings can be shared as an aggregate concern, not individual metrics.
            String label=i.subject().type()==SubjectType.PERSON ? "Too much work in progress in the team"
                    : bounded(i.title()+" — "+i.subject().label());
            riskText.add(label+" ("+i.severity()+").");
            i.explanation().sources().stream().filter(s->s.type()!=SourceType.WORKLOAD && s.type()!=SourceType.PERSON)
                    .limit(3).forEach(sources::add);
        }
        Instant comparisonAt=null;
        switch(kind) {
            case PROJECT -> {
                var report=progress.progress(user,project,null,null,null,null);
                sources.add(links.project(context,SourceType.REPORT,"Project progress report"));
                var overall=report.summary();
                if(overall.percentComplete()!=null) numbers.add(number("completionPercent","Completion ("+overall.percentBasis()+")",overall.percentComplete(),"PERCENT"));
                numbers.add(tasks("totalTasks","Total tasks",overall.totalTasks()));
                numbers.add(tasks("doneTasks","Done tasks",overall.doneTasks()));
                numbers.add(tasks("overdueTasks","Overdue tasks",report.risks().overdueTasks()));
                numbers.add(tasks("blockedTasks","Blocked tasks",report.risks().blockedTasks()));
                facts.add("The project has "+overall.totalTasks()+" top-level tasks, "+overall.doneTasks()+" done, "
                        +overall.inProgressTasks()+" in progress and "+overall.todoTasks()+" to do.");
                facts.add(overall.percentComplete()==null?"Completion percentage is not measurable because there are no tasks."
                        :"Overall completion is "+overall.percentComplete()+"% based on "+overall.percentBasis().name().toLowerCase(Locale.ROOT)+".");
                facts.add("The progress report counts "+report.risks().overdueTasks()+" overdue and "+report.risks().blockedTasks()+" blocked tasks.");
                milestones(context,report.milestones(),facts,sources);
            }
            case SPRINT -> {
                SprintReportResponse report=sprintReports.report(user,sprintId);
                var sprint=report.sprint();
                from=sprint.startDate(); to=sprint.endDate();
                var burndown=sprints.burndown(user,sprintId,BurndownUnit.POINTS,BurndownDays.WORKING);
                sources.add(links.sprint(context,sprintId,"Sprint report and burndown: "+bounded(sprint.name())));
                facts.add("Sprint "+bounded(sprint.name())+" is "+sprint.status()+". Its reporting period is "+from+" through "+to+".");
                if(sprint.goal()!=null && !sprint.goal().isBlank()) facts.add("Recorded sprint goal: "+bounded(sprint.goal())+".");
                else facts.add("No sprint goal was recorded.");
                if(sprint.endedOn()!=null) facts.add("The sprint ended on "+sprint.endedOn()+". These report figures are frozen.");
                if(sprint.goalAchieved()!=null) facts.add("Recorded goal outcome: "+sprint.goalAchieved()+".");
                amount(numbers,facts,"committedTasks","Committed tasks",report.committed());
                amount(numbers,facts,"completedTasks","Completed tasks",report.completed());
                amount(numbers,facts,"addedTasks","Added tasks",report.added());
                amount(numbers,facts,"removedTasks","Removed tasks",report.removed());
                if(report.live()) amount(numbers,facts,"remainingTasks","Remaining tasks",report.notDone());
                else amount(numbers,facts,"carriedOverTasks","Carried-over tasks",report.carriedOver());
                if(burndown.status()!=null) facts.add("Burndown status: "+burndown.status()+".");
                if(burndown.summary().remaining()!=null) facts.add("Burndown remaining: "+burndown.summary().remaining()+" points.");
                if(!report.live()) facts.add("Any live risk findings below describe current context, not conditions at sprint close.");
            }
            case WEEKLY -> {
                from=today.minusDays(6); to=today;
                var report=progress.progress(user,project,from,to,null,null);
                sources.add(links.project(context,SourceType.REPORT,"Weekly project progress report"));
                long created=report.trend().stream().mapToLong(ProgressReportResponse.TrendWeek::created).sum();
                long completed=report.trend().stream().mapToLong(ProgressReportResponse.TrendWeek::completed).sum();
                long changed=progressRepository.changedTasks(project,from.atStartOfDay(ZoneId.systemDefault()).toInstant(),
                        to.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant());
                numbers.add(tasks("createdTasks","Added tasks",created));
                numbers.add(tasks("completedTasks","Completed tasks",completed));
                numbers.add(tasks("changedTasks","Tasks with recorded changes",changed));
                facts.add("During "+from+" through "+to+", "+created+" tasks were added and "+completed+" currently done tasks had their last completion in the period.");
                facts.add(changed+" live top-level tasks had recorded changes. This count can overlap with added or completed tasks and does not count individual events.");
                numbers.add(number("currentRisks","Current risks",riskKeys.size(),"COUNT"));
                var preceding=store.latest(project,Kind.WEEKLY,null).orElse(null);
                if(preceding!=null) {
                    comparisonAt=preceding.response().generatedAt();
                    long newlyObserved=riskKeys.stream().filter(k->!preceding.riskKeys().contains(k)).count();
                    numbers.add(number("newRisks","Newly observed risks",newlyObserved,"COUNT"));
                    facts.add(newlyObserved+" risk findings are newly observed since the previous saved weekly summary. This is not a record of all risks that appeared in the week.");
                } else facts.add("There is no earlier saved weekly summary, so risk novelty cannot be determined.");
            }
        }
        facts.add(active?"There are "+findings.size()+" qualifying current risk findings."
                :"Live risk insights are unavailable for a closed project; historical risks cannot be reconstructed.");
        List<InsightSource> orderedSources = sources.stream()
                .sorted(Comparator.comparing(s -> s.type() != SourceType.REPORT && s.type() != SourceType.SPRINT))
                .toList();
        return new SummaryPack(kind,sprintId,today,from,to,comparisonAt,numbers,orderedSources,riskKeys,facts,riskText);
    }

    private List<Insight> findings(User user,ProjectAccessResult access,LocalDate today,Long sprintId) {
        var facts=riskFacts.load(access,user,today,true,false);
        var context=new InsightContext(access.project().getId(),access.project().getWorkspace().getId(),
                access.project().getWorkspace().getSlug(),access.project().getTemplate(),today,facts);
        List<Insight> all=new ArrayList<>(delays.evaluate(context));
        all.addAll(bottlenecks.evaluate(context));
        Set<Long> sprintTasks=facts.tasks().stream().filter(t->Objects.equals(t.sprintId(),sprintId))
                .map(RiskFacts.Work::id).collect(Collectors.toSet());
        return all.stream().filter(i->sprintId==null
                    || (i.subject().type()==SubjectType.SPRINT && i.subject().id()==sprintId)
                    || (i.subject().type()==SubjectType.TASK && sprintTasks.contains(i.subject().id())))
                .sorted(Comparator.comparing(Insight::severity).reversed()
                        .thenComparing(Comparator.comparingInt(Insight::score).reversed()).thenComparing(Insight::key)).toList();
    }

    private void milestones(AiToolContext context,List<ProgressReportResponse.MilestoneRow> milestones,
                            List<String> facts,Set<InsightSource> sources) {
        facts.add("The project has "+milestones.size()+" milestones.");
        for(var m:milestones.stream().sorted(Comparator.comparing(ProgressReportResponse.MilestoneRow::targetDate,
                Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(ProgressReportResponse.MilestoneRow::id))
                .limit(EVIDENCE_LIMIT).toList()) {
            facts.add("Milestone "+bounded(m.name())+": "+m.status()+", target "+m.targetDate()+", "
                    +(m.progress().percent()==null?"progress not measurable":m.progress().percent()+"% ("+m.progress().basis()+")")+".");
            sources.add(links.milestone(context,m.id(),bounded(m.name())));
        }
    }

    private static void amount(List<KeyNumber> numbers,List<String> facts,String key,String label,SprintReportResponse.Amount amount) {
        if(amount==null) { facts.add(label+": not recorded."); return; }
        numbers.add(tasks(key,label,amount.tasks()));
        facts.add(label+": "+amount.tasks()+" tasks, "+amount.points()+" points.");
    }
    private static KeyNumber tasks(String key,String label,long n) { return number(key,label,n,"TASKS"); }
    private static KeyNumber number(String key,String label,long n,String unit) { return new KeyNumber(key,label,n,unit); }
    private static String bounded(String text) {
        String clean=text.replaceAll("[\\p{Cntrl}]+"," ").replace('<', '‹').replace('>', '›').strip();
        return clean.length()<=240?clean:clean.substring(0,240);
    }
}
