package com.vayurathaEcom.vayuecom.util;

public class EmailTemplates {

    private static final String SIGNATURE =
            "\n\nWarm regards,\n" +
                    "Team Vayuratha\n" +
                    "Vayuratha Private Limited\n" +
                    "support@vayuratha.com | www.vayuratha.com";

    public static String orderPlaced(String name, String orderId, String amount) {
        return "Hi " + name + ",\n\n" +
                "Thank you for shopping with Vayuratha! 🎉\n\n" +
                "Your order has been placed successfully. Here are the details:\n\n" +
                "  Order ID     : " + orderId + "\n" +
                "  Total Amount : ₹" + amount + "\n\n" +
                "We'll keep you updated as your order moves through processing, shipping, and delivery. " +
                "You can track your order anytime from the 'My Orders' section in the app." +
                SIGNATURE;
    }

    public static String statusUpdate(String name, String refId, String newStatus) {
        String readableStatus = newStatus.replace("_", " ");
        return "Hi " + name + ",\n\n" +
                "Here's an update on your request:\n\n" +
                "  Reference ID : " + refId + "\n" +
                "  New Status   : " + readableStatus + "\n\n" +
                "If you have any questions about this update, feel free to reach out to our support team." +
                SIGNATURE;
    }

    public static String orderCancelled(String name, String orderId) {
        return "Hi " + name + ",\n\n" +
                "As requested, your order has been cancelled.\n\n" +
                "  Order ID : " + orderId + "\n\n" +
                "If this was a mistake or you'd like to place a new order, we're just an app away. " +
                "If you've already made a payment for this order, any applicable refund will be processed shortly." +
                SIGNATURE;
    }

    public static String replacementRequested(String name, String orderId, String replacementId) {
        return "Hi " + name + ",\n\n" +
                "We've received your replacement request and our team will review it shortly.\n\n" +
                "  Order ID         : " + orderId + "\n" +
                "  Request ID       : " + replacementId + "\n" +
                "  Current Status   : Pending Review\n\n" +
                "We'll notify you by email as soon as there's an update. Thank you for your patience." +
                SIGNATURE;
    }

    public static String courseEnrolled(String name, String courseName) {
        return "Hi " + name + ",\n\n" +
                "Congratulations and welcome aboard! 🎓\n\n" +
                "You have successfully enrolled in:\n\n" +
                "  Course : " + courseName + "\n\n" +
                "You can track your progress, view course materials, and access your certificate " +
                "(once completed) from the 'My Courses' section in the app. We're excited to have you with us!" +
                SIGNATURE;
    }

    public static String serviceBooked(String name, String serviceName, String date, String time) {
        return "Hi " + name + ",\n\n" +
                "Your service booking has been received successfully.\n\n" +
                "  Service : " + serviceName + "\n" +
                "  Date    : " + date + "\n" +
                "  Time    : " + time + "\n\n" +
                "Our team will confirm your appointment shortly. You'll receive another email once it's confirmed." +
                SIGNATURE;
    }

    public static String appointmentBooked(String name, String service, String date, String time) {
        return "Hi " + name + ",\n\n" +
                "Thank you for booking an appointment with us!\n\n" +
                "  Service : " + service + "\n" +
                "  Date    : " + date + "\n" +
                "  Time    : " + time + "\n\n" +
                "Our team will reach out to you shortly to confirm the details. " +
                "If you need to reschedule or have any questions, please contact our support team." +
                SIGNATURE;
    }

    /** Sent as soon as someone applies for a job from the app. */
    public static String jobApplicationReceived(String applicantName, String jobTitle) {
        return "Hi " + applicantName + ",\n\n" +
                "Thank you for applying for the " + jobTitle + " role at Vayuratha! 🎉\n\n" +
                "We have received your application. Our team will review it and assist you with the next steps.\n\n" +
                "Our hiring process has 3 steps:\n" +
                "  1. Online interview\n" +
                "  2. Test in the Vayuratha app (opens once you clear the online interview)\n" +
                "  3. In-person interview\n\n" +
                "You can follow your progress anytime under Jobs > My Applications in the app." +
                SIGNATURE;
    }

    public static String jobShortlistedInterview(
            String applicantName,
            String jobTitle,
            String templateType,
            String interviewDate,
            String interviewTime,
            String interviewMode,
            String interviewDetails,
            String extraNotes
    ){
        String roundLabel=switch (templateType==null?"":templateType.toUpperCase()){
            case "TECHNICAL_ROUND"->"Technical Round";
            case "SHORTLIST_INTERVIEW"->"Shortlist Interview";
            default -> "Next Round Interview(Shortlist Interview)";
        };

        StringBuilder stringBuilder=new StringBuilder();
        stringBuilder.append("Hi  ").append(applicantName).append("\n\n")
                .append("Congratulations! 🎉 Your resume screening has been cleared and you have been shortlisted for:\n\n")
                .append("  Role           : ").append(jobTitle).append("\n")
                .append("  Interview Round: ").append(roundLabel).append("\n")
                .append("  Interview Date: ").append(interviewDate).append("\n\n")
                .append("  Interview Time: ").append(interviewTime).append("\n\n");
        if(interviewMode!=null && !interviewMode.isBlank()) {
            stringBuilder.append("  Mode: ").append(interviewMode).append("\n\n");
        }

        if(interviewDetails!=null && !interviewDetails.isBlank()){
            stringBuilder.append("  Details: ").append(interviewDetails).append("\n\n");
        }

        if(extraNotes!=null && !extraNotes.isBlank()){
            stringBuilder.append("\nAdditional Instructions:\n").append(extraNotes.trim()).append("\n\n");
        }

        stringBuilder.append("\nPlease reply to this email if you need any clarification or rescheduling assistance.")
                .append(SIGNATURE);

        return stringBuilder.toString();
    }

    /** Sent from the dashboard after all 3 hiring steps are cleared. */
    public static String jobSelected(
            String applicantName,
            String jobTitle,
            String joiningDate,
            String reportingTime,
            String location,
            String details,
            String extraNotes
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("Hi ").append(applicantName).append(",\n\n")
                .append("Congratulations! 🎉 You have cleared all 3 steps (online interview, test and in-person interview) ")
                .append("and we are happy to tell you that you are selected for the role of ").append(jobTitle).append(".\n\n")
                .append("Joining details:\n")
                .append("  Role          : ").append(jobTitle).append("\n")
                .append("  Joining date  : ").append(joiningDate).append("\n")
                .append("  Reporting time: ").append(reportingTime).append("\n");
        if (location != null && !location.isBlank()) {
            sb.append("  Location      : ").append(location).append("\n");
        }
        if (details != null && !details.isBlank()) {
            sb.append("\n").append(details.trim()).append("\n");
        }
        if (extraNotes != null && !extraNotes.isBlank()) {
            sb.append("\nPlease note:\n").append(extraNotes.trim()).append("\n");
        }
        sb.append("\nPlease reply to this email to confirm that you will join, or if you have any questions.")
                .append("\n\nWelcome to the team!")
                .append(SIGNATURE);
        return sb.toString();
    }
}
