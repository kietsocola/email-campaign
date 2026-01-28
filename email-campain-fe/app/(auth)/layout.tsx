import { Mail } from "lucide-react";

export default function AuthLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <div className="min-h-screen flex">
      {/* Left side - Branding */}
      <div className="hidden lg:flex lg:w-1/2 bg-blue-600 p-12 flex-col justify-between">
        <div className="flex items-center gap-2 text-white">
          <Mail className="h-10 w-10" />
          <span className="text-2xl font-bold">EmailCamp</span>
        </div>

        <div className="text-white">
          <h1 className="text-4xl font-bold mb-4">
            Email Campaign Management Made Simple
          </h1>
          <p className="text-blue-100 text-lg">
            Create, schedule, and track your email campaigns with ease.
            Reach your audience effectively with our powerful tools.
          </p>
        </div>

        <div className="text-blue-200 text-sm">
          Trusted by thousands of businesses worldwide
        </div>
      </div>

      {/* Right side - Auth form */}
      <div className="flex-1 flex items-center justify-center p-8 bg-gray-50">
        <div className="w-full max-w-md">{children}</div>
      </div>
    </div>
  );
}
