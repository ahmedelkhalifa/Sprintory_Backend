package team.sprintory_backend.ai.summary.services;

/** Pure template. Same facts and key numbers as AI generation; no invented statistics. */
public final class BasicSummary {
    private BasicSummary() {}
    public static String render(SummaryPack pack) {
        StringBuilder text=new StringBuilder(String.join(" ",pack.facts()));
        if(!pack.mainRisks().isEmpty()) {
            text.append("\n\nThe main current findings are: ").append(String.join(" ",pack.mainRisks()));
            text.append(" Review the linked evidence and consider addressing blockers or approaching deadlines first. ");
            text.append("The findings are advisory and do not change the project's work.");
        } else {
            text.append("\n\nNo qualifying live risk findings are included in this report.");
        }
        switch(pack.kind()) {
            case PROJECT -> text.append(" Use the progress report and milestone views to review remaining work and check whether target dates need attention.");
            case SPRINT -> text.append(" Review the sprint report for changes in scope and the burndown for progress against the plan. ");
            case WEEKLY -> text.append(" Use the linked progress report to review the seven-day activity and decide what needs attention next.");
        }
        return text.toString();
    }
}
